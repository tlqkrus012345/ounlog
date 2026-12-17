package ounlog.payment.controller.response;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.Instant;
import ounlog.order.entity.PaymentMode;
import ounlog.payment.entity.PaymentStatus;
import ounlog.payment.service.result.PaymentConfirmationResult;

public record ConfirmPaymentResponse(
        String orderId,
        int amount,
        PaymentStatus status,
        @JsonInclude(JsonInclude.Include.ALWAYS) @JsonFormat(shape = JsonFormat.Shape.STRING) Instant approvedAt,
        PaymentMode paymentMode) {

    public static ConfirmPaymentResponse from(PaymentConfirmationResult result) {
        return new ConfirmPaymentResponse(
                result.orderId(), result.amount(), result.status(), result.approvedAt(), result.paymentMode());
    }
}
