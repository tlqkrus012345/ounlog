package ounlog.payment.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
public class Payment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long paymentId;

    @Column(nullable = false, updatable = false, unique = true)
    private Long orderId;

    @Column(nullable = false, updatable = false)
    private String paymentKey;

    @Column(nullable = false, updatable = false, unique = true)
    private String idempotencyKey;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private PaymentStatus status;

    @Column(nullable = false, updatable = false)
    private Instant requestedAt;

    private Instant approvedAt;

    private Payment(String paymentKey, Instant requestedAt, Long orderId, String idempotencyKey, PaymentStatus status) {
        this.paymentKey = paymentKey;
        this.requestedAt = requestedAt;
        this.orderId = orderId;
        this.idempotencyKey = idempotencyKey;
        this.status = status;
    }

    public static Payment pending(String paymentKey, Instant requestedAt, Long orderId) {
        String idempotencyKey = UUID.randomUUID().toString();
        return new Payment(paymentKey, requestedAt, orderId, idempotencyKey, PaymentStatus.PENDING);
    }
}
