package ounlog.payment.service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import ounlog.order.entity.Order;
import ounlog.order.entity.PaymentMode;
import ounlog.order.entity.OrderStatus;
import ounlog.order.exception.OrderErrorCode;
import ounlog.order.exception.OrderException;
import ounlog.order.repository.OrderRepository;
import ounlog.payment.entity.Payment;
import ounlog.payment.entity.PaymentStatus;
import ounlog.payment.exception.PaymentErrorCode;
import ounlog.payment.exception.PaymentException;
import ounlog.payment.exception.TossPaymentApiException;
import ounlog.payment.external.TossPaymentClient;
import ounlog.payment.external.TossPaymentResponse;
import ounlog.payment.repository.PaymentRepository;
import ounlog.payment.service.result.PaymentConfirmationResult;

@RequiredArgsConstructor
@Service
public class PaymentService {

    private static final Duration APPROVAL_RETRY_WINDOW = Duration.ofMinutes(10);
    private static final Set<String> APPROVAL_DECLINED_CODES =
            Set.of("REJECT_ACCOUNT_PAYMENT", "REJECT_CARD_PAYMENT", "REJECT_CARD_COMPANY");
    private static final ApprovalResult PENDING_APPROVAL = new ApprovalResult(PaymentStatus.PENDING, null);

    private final OrderRepository orderRepository;
    private final PaymentRepository paymentRepository;
    private final TransactionTemplate transactionTemplate;
    private final TossPaymentClient tossPaymentClient;
    private final Clock clock;

    @Transactional(propagation = Propagation.NEVER)
    public PaymentConfirmationResult confirmPayment(Long memberId, String paymentKey, String orderCode, int amount) {
        ApprovalAttempt attempt = Objects.requireNonNull(transactionTemplate.execute(
                transaction -> reservePayment(memberId, paymentKey, orderCode, amount)));
        if (attempt.status() != PaymentStatus.PENDING) {
            return new PaymentConfirmationResult(
                    attempt.orderCode(), attempt.amount(), attempt.status(), attempt.approvedAt(), attempt.mode());
        }

        ApprovalResult result = clock.instant().isBefore(attempt.requestedAt().plus(APPROVAL_RETRY_WINDOW))
                ? requestApproval(attempt)
                : lookupApproval(attempt);
        return Objects.requireNonNull(transactionTemplate.execute(transaction -> {
            if (result.status() != PaymentStatus.PENDING) {
                recordResult(attempt, result);
            }
            PaymentRepository.PaymentState state = paymentRepository
                    .findPaymentState(attempt.paymentId())
                    .orElseThrow(() -> new PaymentException(PaymentErrorCode.PAYMENT_CONFLICT));
            return new PaymentConfirmationResult(
                    attempt.orderCode(), attempt.amount(), state.getStatus(), state.getApprovedAt(), attempt.mode());
        }));
    }

    private ApprovalAttempt reservePayment(Long memberId, String paymentKey, String orderCode, int amount) {
        Order order = orderRepository
                .findForUpdateByMemberIdAndOrderCode(memberId, orderCode)
                .orElseThrow(() -> new OrderException(OrderErrorCode.ORDER_NOT_FOUND));

        if (order.getAmount() != amount) {
            throw new PaymentException(PaymentErrorCode.PAYMENT_AMOUNT_MISMATCH);
        }

        Payment payment = paymentRepository.findByOrderId(order.getOrderId()).orElseGet(() -> {
            if (order.getStatus() != OrderStatus.PAYMENT_PENDING) {
                throw new PaymentException(PaymentErrorCode.PAYMENT_CONFLICT);
            }
            return paymentRepository.save(Payment.pending(paymentKey, clock.instant(), order.getOrderId()));
        });

        if (!payment.getPaymentKey().equals(paymentKey)
                || (payment.getStatus() == PaymentStatus.PENDING && order.getStatus() != OrderStatus.PAYMENT_PENDING)) {
            throw new PaymentException(PaymentErrorCode.PAYMENT_CONFLICT);
        }

        return new ApprovalAttempt(
                payment.getPaymentId(),
                order.getOrderId(),
                order.getPaymentMode(),
                order.getOrderCode(),
                order.getAmount(),
                payment.getPaymentKey(),
                payment.getIdempotencyKey(),
                payment.getStatus(),
                payment.getRequestedAt(),
                payment.getApprovedAt());
    }

    private ApprovalResult requestApproval(ApprovalAttempt attempt) {
        TossPaymentResponse response;
        try {
            response = tossPaymentClient.confirmPayment(
                    attempt.mode(), attempt.paymentKey(), attempt.orderCode(), attempt.amount(), attempt.idempotencyKey());
        } catch (PaymentException exception) {
            if (exception instanceof TossPaymentApiException providerError
                    && providerError.getHttpStatus().is4xxClientError()
                    && providerError.getProviderCode() != null
                    && APPROVAL_DECLINED_CODES.contains(providerError.getProviderCode())) {
                return new ApprovalResult(PaymentStatus.FAILED, null);
            }

            return lookupApproval(attempt);
        }

        return verifyResponse(attempt, response);
    }

    private ApprovalResult lookupApproval(ApprovalAttempt attempt) {
        try {
            return tossPaymentClient
                    .findPayment(attempt.mode(), attempt.paymentKey())
                    .map(response -> verifyResponse(attempt, response))
                    .orElse(PENDING_APPROVAL);
        } catch (PaymentException ignored) {
            return PENDING_APPROVAL;
        }
    }

    private ApprovalResult verifyResponse(ApprovalAttempt attempt, TossPaymentResponse response) {
        if (!attempt.paymentKey().equals(response.paymentKey())
                || !attempt.orderCode().equals(response.orderId())
                || !Objects.equals(attempt.amount(), response.totalAmount())
                || response.status() == null) {
            throw new PaymentException(PaymentErrorCode.PAYMENT_PROVIDER_UNAVAILABLE);
        }

        return switch (response.status()) {
            case "DONE" -> {
                if (response.approvedAt() == null) {
                    throw new PaymentException(PaymentErrorCode.PAYMENT_PROVIDER_UNAVAILABLE);
                }
                yield new ApprovalResult(PaymentStatus.PAID, response.approvedAt().toInstant());
            }
            case "ABORTED", "EXPIRED", "CANCELED" -> new ApprovalResult(PaymentStatus.FAILED, null);
            case "READY", "IN_PROGRESS", "WAITING_FOR_DEPOSIT" -> PENDING_APPROVAL;
            default -> throw new PaymentException(PaymentErrorCode.PAYMENT_PROVIDER_UNAVAILABLE);
        };
    }

    private void recordResult(ApprovalAttempt attempt, ApprovalResult result) {
        int updated = paymentRepository.completePendingPayment(attempt.paymentId(), result.status(), result.approvedAt());
        if (updated == 1 && result.status() == PaymentStatus.PAID) {
            Order order = orderRepository
                    .findById(attempt.orderId())
                    .orElseThrow(() -> new OrderException(OrderErrorCode.ORDER_NOT_FOUND));
            order.markPaid();
        }
    }

    private record ApprovalAttempt(
            Long paymentId,
            Long orderId,
            PaymentMode mode,
            String orderCode,
            int amount,
            String paymentKey,
            String idempotencyKey,
            PaymentStatus status,
            Instant requestedAt,
            Instant approvedAt) {}

    private record ApprovalResult(PaymentStatus status, Instant approvedAt) {}
}
