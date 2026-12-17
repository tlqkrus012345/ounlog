package ounlog.payment.repository;

import java.time.Instant;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import ounlog.payment.entity.Payment;
import ounlog.payment.entity.PaymentStatus;

public interface PaymentRepository extends JpaRepository<Payment, Long> {

    Optional<Payment> findByOrderId(Long orderId);

    @Query("select p.status as status, p.approvedAt as approvedAt from Payment p where p.paymentId = :paymentId")
    Optional<PaymentState> findPaymentState(Long paymentId);

    @Modifying(clearAutomatically = true)
    @Query("""
            update Payment p set p.status = :status, p.approvedAt = :approvedAt
            where p.paymentId = :paymentId and p.status = ounlog.payment.entity.PaymentStatus.PENDING
            """)
    int completePendingPayment(Long paymentId, PaymentStatus status, Instant approvedAt);

    interface PaymentState {
        PaymentStatus getStatus();

        Instant getApprovedAt();
    }
}
