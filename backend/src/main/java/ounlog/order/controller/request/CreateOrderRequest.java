package ounlog.order.controller.request;

import jakarta.validation.constraints.NotBlank;

public record CreateOrderRequest(@NotBlank String productCode, Boolean testPayment) {}
