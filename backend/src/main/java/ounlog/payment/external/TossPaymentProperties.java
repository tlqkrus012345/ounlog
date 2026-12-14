package ounlog.payment.external;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "payment.toss")
public record TossPaymentProperties(Keys test, Keys live) {

    public record Keys(String clientKey, String secretKey) {
        @Override
        public String toString() {
            return "Keys[redacted]";
        }
    }
}
