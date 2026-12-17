package ounlog.order.controller;

import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import jakarta.validation.Valid;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ounlog.order.controller.request.CreateOrderRequest;
import ounlog.order.controller.response.CreateOrderResponse;
import ounlog.order.service.OrderService;
import ounlog.order.service.result.CreateOrderResult;

@RequiredArgsConstructor
@RequestMapping("/v1/orders")
@RestController
@SecurityScheme(name = "bearerAuth", type = SecuritySchemeType.HTTP, scheme = "bearer", bearerFormat = "JWT")
public class OrderController implements OrderApi {

    private final OrderService orderService;

    @Override
    @PostMapping
    public ResponseEntity<CreateOrderResponse> createOrder(
            @AuthenticationPrincipal Jwt jwt, @Valid @RequestBody CreateOrderRequest request) {
        CreateOrderResult result = orderService.createOrder(
                request.productCode(),
                Long.valueOf(Objects.requireNonNull(jwt.getSubject())),
                Boolean.TRUE.equals(request.testPayment()));
        return ResponseEntity.status(HttpStatus.CREATED).body(CreateOrderResponse.from(result));
    }
}
