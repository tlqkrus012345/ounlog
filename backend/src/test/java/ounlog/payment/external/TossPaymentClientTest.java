package ounlog.payment.external;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.net.SocketTimeoutException;
import java.time.Instant;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import ounlog.order.entity.PaymentMode;
import ounlog.payment.exception.PaymentErrorCode;
import ounlog.payment.exception.PaymentException;
import ounlog.payment.exception.TossPaymentApiException;

class TossPaymentClientTest {

    private static final String BASE_URL = "https://tosspayments.test";
    private static final String PAYMENT_KEY = "pg-payment-fixture";
    private static final String ORDER_CODE = "ORD_FIXTURE";
    private static final String IDEMPOTENCY_KEY = "order-approval-fixture";
    private static final TossPaymentProperties.Keys TEST_KEYS =
            new TossPaymentProperties.Keys("test_gck_fixture", "test_gsk_fixture");
    private static final TossPaymentProperties.Keys LIVE_KEYS =
            new TossPaymentProperties.Keys("live_gck_fixture", "live_gsk_fixture");
    private static final String APPROVED_PAYMENT = """
            {
              "paymentKey": "pg-payment-fixture",
              "orderId": "ORD_FIXTURE",
              "status": "DONE",
              "totalAmount": 5000,
              "approvedAt": "2026-12-15T12:30:00+09:00",
              "method": "카드"
            }
            """;

    private MockRestServiceServer server;
    private TossPaymentClient client;

    @BeforeEach
    void setUp() {
        client = createClient(LIVE_KEYS);
    }

    @AfterEach
    void verifyRequests() {
        server.verify();
    }

    @DisplayName("선택한 모드의 시크릿 키와 별도 멱등키로 결제 승인을 요청한다")
    @ParameterizedTest
    @EnumSource(PaymentMode.class)
    void confirmsWithModeSpecificSecretAndIdempotencyKey(PaymentMode mode) {
        String secretKey = mode == PaymentMode.TEST ? TEST_KEYS.secretKey() : LIVE_KEYS.secretKey();
        server.expect(requestTo(BASE_URL + "/v1/payments/confirm"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header(HttpHeaders.AUTHORIZATION, basicAuth(secretKey)))
                .andExpect(header("Idempotency-Key", IDEMPOTENCY_KEY))
                .andExpect(jsonPath("$.paymentKey").value(PAYMENT_KEY))
                .andExpect(jsonPath("$.orderId").value(ORDER_CODE))
                .andExpect(jsonPath("$.amount").value(5000))
                .andRespond(withSuccess(APPROVED_PAYMENT, MediaType.APPLICATION_JSON));

        TossPaymentResponse payment = client.confirmPayment(mode, PAYMENT_KEY, ORDER_CODE, 5000, IDEMPOTENCY_KEY);

        assertThat(payment.paymentKey()).isEqualTo(PAYMENT_KEY);
        assertThat(payment.orderId()).isEqualTo(ORDER_CODE);
        assertThat(payment.status()).isEqualTo("DONE");
        assertThat(payment.totalAmount()).isEqualTo(5000);
        assertThat(payment.approvedAt().toInstant()).isEqualTo(Instant.parse("2026-12-15T03:30:00Z"));
    }

    @DisplayName("선택한 모드의 시크릿 키로 결제를 조회한다")
    @Test
    void findsPaymentByKey() {
        server.expect(requestTo(BASE_URL + "/v1/payments/" + PAYMENT_KEY))
                .andExpect(method(HttpMethod.GET))
                .andExpect(header(HttpHeaders.AUTHORIZATION, basicAuth(TEST_KEYS.secretKey())))
                .andExpect(request -> assertThat(request.getHeaders().getFirst("Idempotency-Key")).isNull())
                .andRespond(withSuccess(APPROVED_PAYMENT, MediaType.APPLICATION_JSON));

        assertThat(client.findPayment(PaymentMode.TEST, PAYMENT_KEY))
                .hasValueSatisfying(payment -> assertThat(payment.status()).isEqualTo("DONE"));
    }

    @DisplayName("토스가 결제 없음 응답을 반환하면 빈 조회 결과를 반환한다")
    @Test
    void returnsEmptyForPaymentNotFound() {
        server.expect(requestTo(BASE_URL + "/v1/payments/" + PAYMENT_KEY))
                .andRespond(withStatus(HttpStatus.NOT_FOUND)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body("""
                                {"code":"NOT_FOUND_PAYMENT","message":"Payment not found"}
                                """));

        assertThat(client.findPayment(PaymentMode.TEST, PAYMENT_KEY)).isEmpty();
    }

    @DisplayName("토스 오류의 HTTP 상태와 오류 코드를 보존한다")
    @Test
    void preservesProviderErrorCode() {
        server.expect(requestTo(BASE_URL + "/v1/payments/confirm"))
                .andRespond(withStatus(HttpStatus.CONFLICT)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body("""
                                {"code":"IDEMPOTENT_REQUEST_PROCESSING","message":"Processing a prior request"}
                                """));

        assertThatThrownBy(() -> client.confirmPayment(PaymentMode.TEST, PAYMENT_KEY, ORDER_CODE, 5000, IDEMPOTENCY_KEY))
                .isInstanceOfSatisfying(TossPaymentApiException.class, exception -> {
                    assertThat(exception.getHttpStatus()).isEqualTo(HttpStatus.CONFLICT);
                    assertThat(exception.getProviderCode()).isEqualTo("IDEMPOTENT_REQUEST_PROCESSING");
                });
    }

    @DisplayName("라이브 시크릿 키가 비어 있으면 외부 승인을 호출하지 않는다")
    @Test
    void doesNotSendRequestWithoutModeSpecificSecret() {
        var clientWithoutLiveSecret = createClient(new TossPaymentProperties.Keys(LIVE_KEYS.clientKey(), ""));

        assertThatThrownBy(() -> clientWithoutLiveSecret.confirmPayment(
                        PaymentMode.LIVE, PAYMENT_KEY, ORDER_CODE, 5000, IDEMPOTENCY_KEY))
                .isInstanceOfSatisfying(PaymentException.class, exception -> assertThat(exception.getErrorCode())
                        .isEqualTo(PaymentErrorCode.PAYMENT_PROVIDER_UNAVAILABLE));
    }

    @DisplayName("네트워크 타임아웃을 결제 제공자 연결 오류로 처리한다")
    @Test
    void signalsProviderUnavailableForTimeout() {
        server.expect(requestTo(BASE_URL + "/v1/payments/confirm")).andRespond(request -> {
            throw new SocketTimeoutException("simulated timeout");
        });

        assertThatThrownBy(() -> client.confirmPayment(PaymentMode.TEST, PAYMENT_KEY, ORDER_CODE, 5000, IDEMPOTENCY_KEY))
                .isInstanceOfSatisfying(PaymentException.class, exception -> assertThat(exception.getErrorCode())
                        .isEqualTo(PaymentErrorCode.PAYMENT_PROVIDER_UNAVAILABLE));
    }

    private TossPaymentClient createClient(TossPaymentProperties.Keys liveKeys) {
        RestClient.Builder builder = RestClient.builder().baseUrl(BASE_URL);
        server = MockRestServiceServer.bindTo(builder).build();
        return new TossPaymentClient(builder.build(), new TossPaymentProperties(TEST_KEYS, liveKeys, Set.of()));
    }

    private String basicAuth(String secretKey) {
        return "Basic " + HttpHeaders.encodeBasicAuth(secretKey, "", null);
    }
}
