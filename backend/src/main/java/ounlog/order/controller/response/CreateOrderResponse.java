package ounlog.order.controller.response;

import ounlog.order.service.result.CreateOrderResult;

public record CreateOrderResponse(String orderCode, int amount) {
    public static CreateOrderResponse from(CreateOrderResult result) {
        return new CreateOrderResponse(result.orderCode(), result.amount());
    }
}
