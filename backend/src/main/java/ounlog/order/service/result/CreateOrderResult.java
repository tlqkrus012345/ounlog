package ounlog.order.service.result;

public record CreateOrderResult(String orderCode, int amount, String clientKey) {

    public static CreateOrderResult of(String orderCode, int amount, String clientKey) {
        return new CreateOrderResult(orderCode, amount, clientKey);
    }
}
