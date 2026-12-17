package ounlog.order.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import ounlog.product.entity.Product;

@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(name = "orders")
@Entity
public class Order {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long orderId;

    @Column(nullable = false)
    private Long memberId;

    @Column(nullable = false)
    private Long productId;

    @Column(nullable = false)
    private String productName;

    @Column(nullable = false)
    private int productPrice;

    @Column(nullable = false, unique = true)
    private String orderCode;

    @Column(nullable = false)
    private int amount;

    @Column(nullable = false)
    @Enumerated(EnumType.STRING)
    private OrderStatus status;

    @Enumerated(EnumType.STRING)
    @Column(name = "payment_mode", length = 4, nullable = false, updatable = false)
    private PaymentMode paymentMode;

    @Column(nullable = false)
    private Instant createdAt;

    private Order(Long memberId, Product product, String orderCode, PaymentMode paymentMode, Instant createdAt) {
        this.memberId = memberId;
        this.productId = product.getProductId();
        this.productName = product.getProductName();
        this.productPrice = product.getProductPrice();
        this.orderCode = orderCode;
        this.amount = this.productPrice;
        this.status = OrderStatus.PAYMENT_PENDING;
        this.paymentMode = paymentMode;
        this.createdAt = createdAt;
    }

    public static Order createOrder(Long memberId, Product product, PaymentMode paymentMode) {
        String orderCode = createOrderCode();
        return new Order(memberId, product, orderCode, paymentMode, Instant.now());
    }

    public void markPaid() {
        this.status = OrderStatus.PAID;
    }

    public static String createOrderCode() {
        String datePart = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"));
        String randomPart = UUID.randomUUID().toString().substring(0, 13).toUpperCase();
        return "ORD_" + datePart + "_" + randomPart;
    }
}
