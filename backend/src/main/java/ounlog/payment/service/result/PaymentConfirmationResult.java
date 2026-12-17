package ounlog.payment.service.result;

import java.time.Instant;
import ounlog.order.entity.PaymentMode;
import ounlog.payment.entity.PaymentStatus;

public record PaymentConfirmationResult(
        String orderId, int amount, PaymentStatus status, Instant approvedAt, PaymentMode paymentMode) {}
