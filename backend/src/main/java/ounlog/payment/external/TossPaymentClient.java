package ounlog.payment.external;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import ounlog.order.entity.PaymentMode;
import ounlog.payment.exception.PaymentErrorCode;
import ounlog.payment.exception.PaymentException;
import ounlog.payment.exception.TossPaymentApiException;

@Component
public class TossPaymentClient {

    private final RestClient restClient;
    private final TossPaymentProperties properties;

    public TossPaymentClient(
            @Qualifier("tossPaymentRestClient") RestClient restClient, TossPaymentProperties properties) {
        this.restClient = restClient;
        this.properties = properties;
    }

    public TossPaymentResponse confirmPayment(
            PaymentMode mode, String paymentKey, String orderCode, int amount, String idempotencyKey) {
        return readPayment(restClient
                .post()
                .uri("/v1/payments/confirm")
                .headers(headers -> headers.setBasicAuth(secretKeyFor(mode), ""))
                .header("Idempotency-Key", idempotencyKey)
                .contentType(MediaType.APPLICATION_JSON)
                .body(new ConfirmRequest(paymentKey, orderCode, amount)));
    }

    public Optional<TossPaymentResponse> findPayment(PaymentMode mode, String paymentKey) {
        try {
            return Optional.of(readPayment(restClient
                    .get()
                    .uri("/v1/payments/{paymentKey}", paymentKey)
                    .headers(headers -> headers.setBasicAuth(secretKeyFor(mode), ""))));
        } catch (TossPaymentApiException exception) {
            if (exception.getHttpStatus().isSameCodeAs(HttpStatus.NOT_FOUND)
                    && "NOT_FOUND_PAYMENT".equals(exception.getProviderCode())) {
                return Optional.empty();
            }
            throw exception;
        }
    }

    private String secretKeyFor(PaymentMode mode) {
        TossPaymentProperties.Keys keys = properties.keysFor(mode);
        if (keys == null || !StringUtils.hasText(keys.secretKey())) {
            throw new PaymentException(PaymentErrorCode.PAYMENT_PROVIDER_UNAVAILABLE);
        }
        return keys.secretKey();
    }

    private TossPaymentResponse readPayment(RestClient.RequestHeadersSpec<?> request) {
        try {
            TossPaymentResponse response = request.retrieve().body(TossPaymentResponse.class);
            if (response == null) {
                throw new PaymentException(PaymentErrorCode.PAYMENT_PROVIDER_UNAVAILABLE);
            }
            return response;
        } catch (RestClientResponseException exception) {
            throw new TossPaymentApiException(exception.getStatusCode(), readErrorCode(exception));
        } catch (RestClientException exception) {
            throw new PaymentException(PaymentErrorCode.PAYMENT_PROVIDER_UNAVAILABLE);
        }
    }

    private String readErrorCode(RestClientResponseException exception) {
        try {
            ErrorResponse body = exception.getResponseBodyAs(ErrorResponse.class);
            return body == null ? null : body.code();
        } catch (RestClientException ignored) {
            return null;
        }
    }

    private record ConfirmRequest(String paymentKey, String orderId, int amount) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record ErrorResponse(String code) {}
}
