package ounlog.payment.exception;

import lombok.Getter;
import org.springframework.http.HttpStatusCode;

@Getter
public class TossPaymentApiException extends PaymentException {

    private final HttpStatusCode httpStatus;
    private final String providerCode;

    public TossPaymentApiException(HttpStatusCode httpStatus, String providerCode) {
        super(PaymentErrorCode.PAYMENT_PROVIDER_UNAVAILABLE);
        this.httpStatus = httpStatus;
        this.providerCode = providerCode;
    }
}
