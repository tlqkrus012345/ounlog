package ounlog.order.entity;

import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
public enum OrderStatus {
    PAYMENT_PENDING("결제 대기 중"),
    PAID("결제 완료");

    private final String explain;
}
