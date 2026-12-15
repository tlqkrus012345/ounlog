package ounlog.order.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import ounlog.order.entity.Order;
import ounlog.order.entity.PaymentMode;
import ounlog.order.exception.OrderErrorCode;
import ounlog.order.exception.OrderException;
import ounlog.order.repository.OrderRepository;
import ounlog.order.service.result.CreateOrderResult;
import ounlog.payment.external.TossPaymentProperties;
import ounlog.product.entity.Product;
import ounlog.product.exception.ProductErrorCode;
import ounlog.product.exception.ProductException;
import ounlog.product.repository.ProductRepository;

@RequiredArgsConstructor
@Service
public class OrderService {

    private final ProductRepository productRepository;
    private final OrderRepository orderRepository;
    private final TossPaymentProperties tossPaymentProperties;

    public CreateOrderResult createOrder(String productCode, Long memberId, boolean testPayment) {
        if (testPayment && !tossPaymentProperties.canTest(memberId)) {
            throw new OrderException(OrderErrorCode.TEST_PAYMENT_FORBIDDEN);
        }

        PaymentMode mode = testPayment ? PaymentMode.TEST : PaymentMode.LIVE;
        TossPaymentProperties.Keys keys = tossPaymentProperties.keysFor(mode);
        if (keys == null || !StringUtils.hasText(keys.clientKey()) || !StringUtils.hasText(keys.secretKey())) {
            throw new OrderException(OrderErrorCode.PAYMENT_MODE_UNAVAILABLE);
        }

        Product product = productRepository
                .findByProductCode(productCode)
                .orElseThrow(() -> new ProductException(ProductErrorCode.PRODUCT_NOT_FOUND));

        Order order = Order.createOrder(memberId, product, mode);

        orderRepository.save(order);

        return CreateOrderResult.of(order.getOrderCode(), order.getAmount(), keys.clientKey());
    }
}
