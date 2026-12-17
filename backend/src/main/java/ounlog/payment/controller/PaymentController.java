package ounlog.payment.controller;

import jakarta.validation.Valid;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ounlog.payment.controller.request.ConfirmPaymentRequest;
import ounlog.payment.controller.response.ConfirmPaymentResponse;
import ounlog.payment.entity.PaymentStatus;
import ounlog.payment.service.PaymentService;
import ounlog.payment.service.result.PaymentConfirmationResult;

@RequiredArgsConstructor
@RequestMapping("/v1/payments")
@RestController
public class PaymentController implements PaymentApi {

    private final PaymentService paymentService;

    @Override
    @PostMapping("/confirm")
    public ResponseEntity<ConfirmPaymentResponse> confirmPayment(
            @AuthenticationPrincipal Jwt jwt, @Valid @RequestBody ConfirmPaymentRequest request) {
        PaymentConfirmationResult result = paymentService.confirmPayment(
                Long.valueOf(Objects.requireNonNull(jwt.getSubject())),
                request.paymentKey(),
                request.orderId(),
                request.amount());

        HttpStatus status = result.status() == PaymentStatus.PENDING ? HttpStatus.ACCEPTED : HttpStatus.OK;
        return ResponseEntity.status(status)
                .cacheControl(CacheControl.noStore())
                .body(ConfirmPaymentResponse.from(result));
    }
}
