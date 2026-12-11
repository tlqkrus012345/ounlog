package ounlog.order.exception;

import ounlog.common.exception.BusinessException;

public class OrderException extends BusinessException {

    public OrderException(OrderErrorCode errorCode) {
        super(errorCode);
    }
}
