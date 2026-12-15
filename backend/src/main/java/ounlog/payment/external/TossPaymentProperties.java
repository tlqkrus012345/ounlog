package ounlog.payment.external;

import java.util.Set;
import org.springframework.boot.context.properties.ConfigurationProperties;
import ounlog.order.entity.PaymentMode;

@ConfigurationProperties(prefix = "payment.toss")
public record TossPaymentProperties(Keys test, Keys live, Set<Long> testMemberIds) {

    public boolean canTest(Long memberId) {
        return testMemberIds != null && testMemberIds.contains(memberId);
    }

    public Keys keysFor(PaymentMode mode) {
        return switch (mode) {
            case TEST -> test;
            case LIVE -> live;
        };
    }

    public record Keys(String clientKey, String secretKey) {
        @Override
        public String toString() {
            return "Keys[redacted]";
        }
    }
}
