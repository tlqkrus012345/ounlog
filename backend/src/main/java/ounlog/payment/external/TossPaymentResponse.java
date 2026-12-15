package ounlog.payment.external;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.time.OffsetDateTime;

@JsonIgnoreProperties(ignoreUnknown = true)
public record TossPaymentResponse(
        String paymentKey, String orderId, String status, Integer totalAmount, OffsetDateTime approvedAt) {}
