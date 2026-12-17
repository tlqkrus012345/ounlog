package ounlog.payment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.time.Clock;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import ounlog.auth.service.AuthenticationService;
import ounlog.auth.service.LoginCommand;
import ounlog.config.MysqlTestContainerConfig;
import ounlog.member.entity.Member;
import ounlog.member.repository.MemberRepository;
import ounlog.order.entity.Order;
import ounlog.order.entity.OrderStatus;
import ounlog.order.entity.PaymentMode;
import ounlog.order.repository.OrderRepository;
import ounlog.payment.entity.Payment;
import ounlog.payment.entity.PaymentStatus;
import ounlog.payment.exception.PaymentErrorCode;
import ounlog.payment.exception.PaymentException;
import ounlog.payment.exception.TossPaymentApiException;
import ounlog.payment.external.TossPaymentClient;
import ounlog.payment.external.TossPaymentResponse;
import ounlog.payment.repository.PaymentRepository;
import ounlog.product.repository.ProductRepository;

@Import(MysqlTestContainerConfig.class)
@SpringBootTest
@AutoConfigureMockMvc
class PaymentServiceIntegrationTest {

    private static final int AMOUNT = 5000;
    private static final String PAYMENT_KEY = "pg-payment-fixture";
    private static final OffsetDateTime APPROVED_AT = OffsetDateTime.parse("2026-12-15T12:30:00+09:00");

    @Autowired
    MockMvc mvc;

    @Autowired
    AuthenticationService authenticationService;

    @Autowired
    PasswordEncoder passwordEncoder;

    @Autowired
    OrderRepository orderRepository;

    @Autowired
    PaymentRepository paymentRepository;

    @Autowired
    ProductRepository productRepository;

    @Autowired
    MemberRepository memberRepository;

    @Autowired
    JdbcTemplate jdbcTemplate;

    @Autowired
    Clock clock;

    @MockitoBean
    TossPaymentClient tossPaymentClient;

    private Order order;
    private String accessToken;

    @BeforeEach
    void createOrder() {
        String fixture = UUID.randomUUID().toString();
        String email = fixture + "@example.com";
        String password = "payment-test-password";
        Member member = memberRepository.saveAndFlush(Member.signup(email, passwordEncoder.encode(password)));
        accessToken = authenticationService.login(new LoginCommand(email, password)).accessToken();
        jdbcTemplate.update(
                "INSERT INTO product (product_code, product_name, product_price) VALUES (?, ?, ?)",
                fixture,
                "결제 테스트 상품",
                AMOUNT);
        var product = productRepository.findByProductCode(fixture).orElseThrow();
        order = orderRepository.saveAndFlush(Order.createOrder(member.getMemberId(), product, PaymentMode.TEST));
    }

    @DisplayName("승인을 저장하고 최초 요청과 재요청에 200 PAID 및 주문의 결제 모드를 반환한다")
    @ParameterizedTest
    @EnumSource(PaymentMode.class)
    void commitsReservationBeforeApprovalAndPersistsResult(PaymentMode mode) throws Exception {
        if (order.getPaymentMode() != mode) {
            var product = productRepository.findById(order.getProductId()).orElseThrow();
            order = orderRepository.saveAndFlush(Order.createOrder(order.getMemberId(), product, mode));
        }
        given(tossPaymentClient.confirmPayment(
                        eq(mode), eq(PAYMENT_KEY), eq(order.getOrderCode()), eq(AMOUNT), anyString()))
                .willAnswer(invocation -> {
                    assertThat(TransactionSynchronizationManager.isActualTransactionActive()).isFalse();
                    Payment reserved = payment();
                    assertThat(reserved.getStatus()).isEqualTo(PaymentStatus.PENDING);
                    assertThat(reserved.getIdempotencyKey())
                            .isNotEqualTo(PAYMENT_KEY)
                            .isEqualTo(invocation.getArgument(4));
                    return approvedPayment();
                });

        expectConfirmation(confirm(), HttpStatus.OK, PaymentStatus.PAID);
        expectConfirmation(confirm(), HttpStatus.OK, PaymentStatus.PAID);

        assertPaid();
        verify(tossPaymentClient)
                .confirmPayment(mode, PAYMENT_KEY, order.getOrderCode(), AMOUNT, payment().getIdempotencyKey());
    }

    @DisplayName("카드 승인 거절을 저장하고 최초 요청과 재요청에 200 FAILED를 반환한다")
    @Test
    void recordsDefiniteDecline() throws Exception {
        given(tossPaymentClient.confirmPayment(
                        eq(PaymentMode.TEST), eq(PAYMENT_KEY), eq(order.getOrderCode()), eq(AMOUNT), anyString()))
                .willThrow(new TossPaymentApiException(HttpStatus.FORBIDDEN, "REJECT_CARD_PAYMENT"));

        expectConfirmation(confirm(), HttpStatus.OK, PaymentStatus.FAILED);
        expectConfirmation(confirm(), HttpStatus.OK, PaymentStatus.FAILED);

        assertThat(payment().getStatus()).isEqualTo(PaymentStatus.FAILED);
        assertThat(payment().getApprovedAt()).isNull();
        assertThat(orderStatus()).isEqualTo(OrderStatus.PAYMENT_PENDING);
        verify(tossPaymentClient)
                .confirmPayment(PaymentMode.TEST, PAYMENT_KEY, order.getOrderCode(), AMOUNT, payment().getIdempotencyKey());
    }

    @DisplayName("승인 응답 유실 후 202를 반환하고 같은 멱등키로 재시도해 200 PAID로 복구한다")
    @Test
    void recoversLostResponseWithSameIdempotencyKey() throws Exception {
        given(tossPaymentClient.confirmPayment(
                        eq(PaymentMode.TEST), eq(PAYMENT_KEY), eq(order.getOrderCode()), eq(AMOUNT), anyString()))
                .willThrow(new PaymentException(PaymentErrorCode.PAYMENT_PROVIDER_UNAVAILABLE));
        given(tossPaymentClient.findPayment(PaymentMode.TEST, PAYMENT_KEY))
                .willReturn(Optional.empty())
                .willReturn(Optional.of(approvedPayment()));

        expectConfirmation(confirm(), HttpStatus.ACCEPTED, PaymentStatus.PENDING);
        Payment reserved = payment();
        assertThat(reserved.getStatus()).isEqualTo(PaymentStatus.PENDING);
        assertThat(orderStatus()).isEqualTo(OrderStatus.PAYMENT_PENDING);

        expectConfirmation(confirm(), HttpStatus.OK, PaymentStatus.PAID);

        assertPaid();
        assertThat(payment().getPaymentId()).isEqualTo(reserved.getPaymentId());
        verify(tossPaymentClient, times(2))
                .confirmPayment(PaymentMode.TEST, PAYMENT_KEY, order.getOrderCode(), AMOUNT, reserved.getIdempotencyKey());
        verify(tossPaymentClient, times(2)).findPayment(PaymentMode.TEST, PAYMENT_KEY);
    }

    @DisplayName("요청 후 10분이 지난 결제는 토스 조회로만 승인을 복구한다")
    @Test
    void recoversApprovalThroughLookupAfterRetryWindow() throws Exception {
        Payment reserved = savePendingPaymentAtRetryDeadline();
        given(tossPaymentClient.findPayment(PaymentMode.TEST, PAYMENT_KEY))
                .willReturn(Optional.of(approvedPayment()));

        expectConfirmation(confirm(), HttpStatus.OK, PaymentStatus.PAID);

        assertPaid();
        assertThat(payment().getPaymentId()).isEqualTo(reserved.getPaymentId());
        verify(tossPaymentClient).findPayment(PaymentMode.TEST, PAYMENT_KEY);
        verifyNoMoreInteractions(tossPaymentClient);
    }

    @DisplayName("조회에서 결제 만료가 확인되면 FAILED를 저장한다")
    @Test
    void recordsExpiredPaymentFoundThroughLookup() throws Exception {
        savePendingPaymentAtRetryDeadline();
        given(tossPaymentClient.findPayment(PaymentMode.TEST, PAYMENT_KEY))
                .willReturn(Optional.of(
                        new TossPaymentResponse(PAYMENT_KEY, order.getOrderCode(), "EXPIRED", AMOUNT, null)));

        expectConfirmation(confirm(), HttpStatus.OK, PaymentStatus.FAILED);

        assertThat(payment().getStatus()).isEqualTo(PaymentStatus.FAILED);
        assertThat(orderStatus()).isEqualTo(OrderStatus.PAYMENT_PENDING);
        verify(tossPaymentClient).findPayment(PaymentMode.TEST, PAYMENT_KEY);
        verifyNoMoreInteractions(tossPaymentClient);
    }

    @DisplayName("10분이 지난 결제를 조회할 수 없거나 결과를 검증할 수 없으면 202 PENDING을 반환한다")
    @Test
    void keepsPaymentPendingWhenLookupCannotConfirmResult() throws Exception {
        Payment reserved = savePendingPaymentAtRetryDeadline();
        given(tossPaymentClient.findPayment(PaymentMode.TEST, PAYMENT_KEY))
                .willReturn(Optional.empty())
                .willThrow(new PaymentException(PaymentErrorCode.PAYMENT_PROVIDER_UNAVAILABLE))
                .willReturn(Optional.of(
                        new TossPaymentResponse(PAYMENT_KEY, order.getOrderCode(), "DONE", AMOUNT + 1, APPROVED_AT)));

        expectConfirmation(confirm(), HttpStatus.ACCEPTED, PaymentStatus.PENDING);
        expectConfirmation(confirm(), HttpStatus.ACCEPTED, PaymentStatus.PENDING);
        expectConfirmation(confirm(), HttpStatus.ACCEPTED, PaymentStatus.PENDING);

        Payment pending = payment();
        assertThat(pending.getPaymentId()).isEqualTo(reserved.getPaymentId());
        assertThat(pending.getStatus()).isEqualTo(PaymentStatus.PENDING);
        assertThat(pending.getApprovedAt()).isNull();
        assertThat(orderStatus()).isEqualTo(OrderStatus.PAYMENT_PENDING);
        verify(tossPaymentClient, times(3)).findPayment(PaymentMode.TEST, PAYMENT_KEY);
        verifyNoMoreInteractions(tossPaymentClient);
    }

    @DisplayName("토스 응답이 주문 금액과 다르면 결제와 주문을 승인 상태로 변경하지 않는다")
    @Test
    void rejectsProviderResponseWithDifferentAmount() throws Exception {
        given(tossPaymentClient.confirmPayment(
                        eq(PaymentMode.TEST), eq(PAYMENT_KEY), eq(order.getOrderCode()), eq(AMOUNT), anyString()))
                .willReturn(new TossPaymentResponse(PAYMENT_KEY, order.getOrderCode(), "DONE", AMOUNT + 1, APPROVED_AT));

        confirm().andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.code").value("PAYMENT_PROVIDER_UNAVAILABLE"));
        assertThat(payment().getStatus()).isEqualTo(PaymentStatus.PENDING);
        assertThat(payment().getApprovedAt()).isNull();
        assertThat(orderStatus()).isEqualTo(OrderStatus.PAYMENT_PENDING);
    }

    @DisplayName("가상계좌 입금 대기 응답은 결제와 주문을 대기 상태로 유지한다")
    @Test
    void leavesDepositPending() throws Exception {
        given(tossPaymentClient.confirmPayment(
                        eq(PaymentMode.TEST), eq(PAYMENT_KEY), eq(order.getOrderCode()), eq(AMOUNT), anyString()))
                .willReturn(new TossPaymentResponse(PAYMENT_KEY, order.getOrderCode(), "WAITING_FOR_DEPOSIT", AMOUNT, null));

        expectConfirmation(confirm(), HttpStatus.ACCEPTED, PaymentStatus.PENDING);

        assertThat(payment().getStatus()).isEqualTo(PaymentStatus.PENDING);
        assertThat(orderStatus()).isEqualTo(OrderStatus.PAYMENT_PENDING);
    }

    @DisplayName("요청 금액이 주문 금액과 다르면 결제를 저장하거나 토스를 호출하지 않는다")
    @Test
    void rejectsRequestWithDifferentAmountBeforeApproval() throws Exception {
        confirm(AMOUNT + 1).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("PAYMENT_AMOUNT_MISMATCH"));
        assertThat(paymentRepository.findByOrderId(order.getOrderId())).isEmpty();
        verifyNoInteractions(tossPaymentClient);
    }

    @DisplayName("동시 요청은 같은 멱등키를 사용하고 뒤늦은 대기 응답에도 저장된 PAID를 반환한다")
    @Test
    void sharesReservationBetweenConcurrentRequests() throws Exception {
        CyclicBarrier requests = new CyclicBarrier(2);
        CountDownLatch paidResponseReturned = new CountDownLatch(1);
        AtomicInteger attempts = new AtomicInteger();
        given(tossPaymentClient.confirmPayment(
                        eq(PaymentMode.TEST), eq(PAYMENT_KEY), eq(order.getOrderCode()), eq(AMOUNT), anyString()))
                .willAnswer(invocation -> {
                    boolean first = attempts.getAndIncrement() == 0;
                    requests.await(10, TimeUnit.SECONDS);
                    if (first) {
                        return approvedPayment();
                    }
                    assertThat(paidResponseReturned.await(10, TimeUnit.SECONDS)).isTrue();
                    return new TossPaymentResponse(PAYMENT_KEY, order.getOrderCode(), "IN_PROGRESS", AMOUNT, null);
                });

        Callable<Void> approveViaApi = () -> {
            try {
                expectConfirmation(confirm(), HttpStatus.OK, PaymentStatus.PAID);
            } finally {
                paidResponseReturned.countDown();
            }
            return null;
        };
        try (var executor = Executors.newFixedThreadPool(2)) {
            var first = executor.submit(approveViaApi);
            var second = executor.submit(approveViaApi);
            first.get(15, TimeUnit.SECONDS);
            second.get(15, TimeUnit.SECONDS);
        }

        ArgumentCaptor<String> keys = ArgumentCaptor.forClass(String.class);
        verify(tossPaymentClient, times(2))
                .confirmPayment(eq(PaymentMode.TEST), eq(PAYMENT_KEY), eq(order.getOrderCode()), eq(AMOUNT), keys.capture());
        String storedKey = payment().getIdempotencyKey();
        assertThat(keys.getAllValues()).containsExactly(storedKey, storedKey);
        assertThat(jdbcTemplate.queryForObject(
                        "SELECT count(*) FROM payment WHERE order_id = ?", Integer.class, order.getOrderId()))
                .isEqualTo(1);
        assertPaid();
    }

    @DisplayName("이미 처리 중인 승인과 조회 오류가 겹치면 202 PENDING을 반환한다")
    @Test
    void reportsPendingWhenApprovalIsInProgressAndLookupFails() throws Exception {
        given(tossPaymentClient.confirmPayment(
                        eq(PaymentMode.TEST), eq(PAYMENT_KEY), eq(order.getOrderCode()), eq(AMOUNT), anyString()))
                .willThrow(new TossPaymentApiException(HttpStatus.CONFLICT, "IDEMPOTENT_REQUEST_PROCESSING"));
        given(tossPaymentClient.findPayment(PaymentMode.TEST, PAYMENT_KEY))
                .willThrow(new PaymentException(PaymentErrorCode.PAYMENT_PROVIDER_UNAVAILABLE));

        expectConfirmation(confirm(), HttpStatus.ACCEPTED, PaymentStatus.PENDING);

        assertThat(payment().getStatus()).isEqualTo(PaymentStatus.PENDING);
        assertThat(orderStatus()).isEqualTo(OrderStatus.PAYMENT_PENDING);
    }

    private ResultActions confirm() throws Exception {
        return confirm(AMOUNT);
    }

    private ResultActions confirm(int amount) throws Exception {
        return mvc.perform(post("/v1/payments/confirm")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"paymentKey":"%s","orderId":"%s","amount":%d}
                        """.formatted(PAYMENT_KEY, order.getOrderCode(), amount)));
    }

    private void expectConfirmation(ResultActions response, HttpStatus httpStatus, PaymentStatus paymentStatus)
            throws Exception {
        response.andExpect(status().is(httpStatus.value()))
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
                .andExpect(jsonPath("$.orderId").value(order.getOrderCode()))
                .andExpect(jsonPath("$.amount").value(AMOUNT))
                .andExpect(jsonPath("$.status").value(paymentStatus.name()))
                .andExpect(jsonPath("$.paymentMode").value(order.getPaymentMode().name()))
                .andExpect(jsonPath("$.paymentKey").doesNotExist())
                .andExpect(jsonPath("$.idempotencyKey").doesNotExist());
        if (paymentStatus == PaymentStatus.PAID) {
            response.andExpect(jsonPath("$.approvedAt").value(APPROVED_AT.toInstant().toString()));
        } else {
            response.andExpect(jsonPath("$.approvedAt").value(nullValue()));
        }
    }

    private TossPaymentResponse approvedPayment() {
        return new TossPaymentResponse(PAYMENT_KEY, order.getOrderCode(), "DONE", AMOUNT, APPROVED_AT);
    }

    private Payment savePendingPaymentAtRetryDeadline() {
        return paymentRepository.saveAndFlush(
                Payment.pending(PAYMENT_KEY, clock.instant().minus(Duration.ofMinutes(10)), order.getOrderId()));
    }

    private Payment payment() {
        return paymentRepository.findByOrderId(order.getOrderId()).orElseThrow();
    }

    private OrderStatus orderStatus() {
        return orderRepository.findById(order.getOrderId()).orElseThrow().getStatus();
    }

    private void assertPaid() {
        Payment payment = payment();
        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.PAID);
        assertThat(payment.getApprovedAt()).isEqualTo(APPROVED_AT.toInstant());
        assertThat(orderStatus()).isEqualTo(OrderStatus.PAID);
    }
}
