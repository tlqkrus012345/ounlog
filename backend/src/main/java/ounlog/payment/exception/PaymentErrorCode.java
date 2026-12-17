package ounlog.payment.exception;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import ounlog.common.exception.ErrorCode;

@Getter
@RequiredArgsConstructor
public enum PaymentErrorCode implements ErrorCode {
    PAYMENT_AMOUNT_MISMATCH(HttpStatus.BAD_REQUEST, "PAYMENT_AMOUNT_MISMATCH", "이 주문의 결제를 확인할 수 없습니다."),
    PAYMENT_CONFLICT(HttpStatus.CONFLICT, "PAYMENT_CONFLICT", "이 주문의 결제를 확인할 수 없습니다."),
    PAYMENT_PROVIDER_UNAVAILABLE(
            HttpStatus.SERVICE_UNAVAILABLE, "PAYMENT_PROVIDER_UNAVAILABLE", "잠시 후 결제 상태를 다시 확인해 주세요.");
    private final HttpStatus status;
    private final String code;
    private final String message;
}
