package ounlog.order.service.result;

public record CreateOrderResult(String orderCode, int amount) {

    public static CreateOrderResult of(String orderCode, int amount) {
        return new CreateOrderResult(orderCode, amount);
    }
}
