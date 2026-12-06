package ounlog.order.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.NonNull;
import ounlog.product.entity.Product;

@Getter
@RequiredArgsConstructor(access = AccessLevel.PROTECTED)
@Table(name = "orders")
@Entity
public class Order {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long orderId;

    @Column(nullable = false)
    private Long memberId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;

    @Column(nullable = false, unique = true)
    private String orderCode;

    @Column(nullable = false)
    private int amount;

    @Column(nullable = false)
    @Enumerated(EnumType.STRING)
    private OrderStatus status;

    @Column(nullable = false)
    private Instant createdAt;

    private Order(Long memberId, Product product, String orderCode, int amount, OrderStatus status, Instant createdAt) {
        this.memberId = memberId;
        this.product = product;
        this.orderCode = orderCode;
        this.amount = amount;
        this.status = status;
        this.createdAt = createdAt;
    }

    public static Order createOrder(Long memberId, Product product) {
        String orderCode = createOrderCode();
        return new Order(
                memberId, product, orderCode, product.getProductPrice(), OrderStatus.PAYMENT_PENDING, Instant.now());
    }

    public static String createOrderCode() {
        String datePart = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"));
        String randomPart = UUID.randomUUID().toString().substring(0, 13).toUpperCase();
        return "ORD_" + datePart + "_" + randomPart;
    }
}
