package ounlog.order.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import ounlog.order.entity.Order;
import ounlog.order.repository.OrderRepository;
import ounlog.order.service.result.CreateOrderResult;
import ounlog.product.entity.Product;
import ounlog.product.exception.ProductErrorCode;
import ounlog.product.exception.ProductException;
import ounlog.product.repository.ProductRepository;

@RequiredArgsConstructor
@Service
public class OrderService {

    private final ProductRepository productRepository;
    private final OrderRepository orderRepository;

    public CreateOrderResult createOrder(String productCode, Long memberId) {
        Product product = productRepository
                .findByProductCode(productCode)
                .orElseThrow(() -> new ProductException(ProductErrorCode.PRODUCT_NOT_FOUND));

        Order order = Order.createOrder(memberId, product);

        orderRepository.save(order);

        return CreateOrderResult.of(order.getOrderCode(), order.getAmount());
    }
}
