package ounlog.payment.external;

import lombok.Getter;
import org.springframework.http.HttpStatusCode;

@Getter
public class TossPaymentApiException extends RuntimeException {

    private final HttpStatusCode httpStatus;
    private final String providerCode;

    public TossPaymentApiException(HttpStatusCode httpStatus, String providerCode) {
        super("Toss Payments API returned HTTP " + httpStatus.value());
        this.httpStatus = httpStatus;
        this.providerCode = providerCode;
    }
}
