package ounlog.payment.service;

import java.time.Instant;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import ounlog.order.entity.Order;
import ounlog.order.entity.OrderStatus;
import ounlog.order.exception.OrderErrorCode;
import ounlog.order.exception.OrderException;
import ounlog.order.repository.OrderRepository;
import ounlog.payment.entity.Payment;
import ounlog.payment.exception.PaymentErrorCode;
import ounlog.payment.exception.PaymentException;
import ounlog.payment.external.TossPaymentClient;
import ounlog.payment.repository.PaymentRepository;

@RequiredArgsConstructor
@Service
public class PaymentService {

    private final OrderRepository orderRepository;
    private final PaymentRepository paymentRepository;
    private final TossPaymentClient tossPaymentClient;
    private final TransactionTemplate transactionTemplate;

    public void confirmPayment(Long memberId, String paymentKey, String orderCode, int amount) {
        Order order = orderRepository
                .findByMemberIdAndOrderCode(memberId, orderCode)
                .orElseThrow(() -> new OrderException(OrderErrorCode.ORDER_NOT_FOUND));

        if (order.getAmount() != amount) {
            throw new PaymentException(PaymentErrorCode.PAYMENT_AMOUNT_MISMATCH);
        }

        Payment payment = paymentRepository.findByOrderId(order.getOrderId()).orElseGet(() -> {
            if (order.getStatus() != OrderStatus.PAYMENT_PENDING) {
                throw new PaymentException(PaymentErrorCode.PAYMENT_CONFLICT);
            }
            return paymentRepository.save(Payment.pending(paymentKey, Instant.now(), order.getOrderId()));
        });

        if (!payment.getPaymentKey().equals(paymentKey)) {
            throw new PaymentException(PaymentErrorCode.PAYMENT_CONFLICT);
        }

        tossPaymentClient.confirmPayment(paymentKey, orderCode,  amount, payment.getPaymentKey());
    }
}
