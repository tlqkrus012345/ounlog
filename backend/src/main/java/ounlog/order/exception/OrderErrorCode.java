package ounlog.order.exception;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import ounlog.common.exception.ErrorCode;

@Getter
@RequiredArgsConstructor
public enum OrderErrorCode implements ErrorCode {
    ORDER_NOT_FOUND(HttpStatus.NOT_FOUND, "ORDER_NOT_FOUND", "주문 내역이 없습니다."),
    TEST_PAYMENT_FORBIDDEN(HttpStatus.FORBIDDEN, "TEST_PAYMENT_FORBIDDEN", "테스트 결제 권한이 없습니다."),
    PAYMENT_MODE_UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE, "PAYMENT_MODE_UNAVAILABLE", "현재 선택한 방식으로 결제할 수 없습니다.");
    private final HttpStatus status;
    private final String code;
    private final String message;
}
