package ounlog.payment.exception;

import ounlog.common.exception.BusinessException;

public class PaymentException extends BusinessException {
    public PaymentException(PaymentErrorCode errorCode) {
        super(errorCode);
    }
}
