package ounlog.order.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ounlog.order.entity.Order;
import ounlog.order.repository.OrderRepository;
import ounlog.order.service.result.CreateOrderResult;
import ounlog.product.entity.Product;
import ounlog.product.exception.ProductErrorCode;
import ounlog.product.exception.ProductException;
import ounlog.product.repository.ProductRepository;

@ExtendWith(MockitoExtension.class)
class OrderServiceTest {

    @Mock
    OrderRepository orderRepository;

    @Mock
    ProductRepository productRepository;

    @InjectMocks
    OrderService orderService;

    @DisplayName("등록된 상품의 가격으로 회원 주문을 저장하고 같은 주문 코드와 금액을 반환한다")
    @Test
    void createsOrderUsingStoredProductPrice() {
        // given
        String productCode = "TEST_PASS";
        Long memberId = 1L;
        int productPrice = 6300;
        Product product = mock(Product.class);
        given(product.getProductId()).willReturn(10L);
        given(product.getProductName()).willReturn("이용권");
        given(product.getProductPrice()).willReturn(productPrice);
        given(productRepository.findByProductCode(productCode)).willReturn(Optional.of(product));

        // when
        CreateOrderResult result = orderService.createOrder(productCode, memberId);

        // then
        ArgumentCaptor<Order> orderCaptor = ArgumentCaptor.forClass(Order.class);
        verify(orderRepository).save(orderCaptor.capture());
        Order savedOrder = orderCaptor.getValue();
        assertThat(savedOrder.getMemberId()).isEqualTo(memberId);
        assertThat(savedOrder.getProductId()).isEqualTo(10L);
        assertThat(savedOrder.getProductName()).isEqualTo("이용권");
        assertThat(savedOrder.getProductPrice()).isEqualTo(productPrice);
        assertThat(savedOrder.getAmount()).isEqualTo(productPrice);
        assertThat(result.orderCode()).isNotBlank().isEqualTo(savedOrder.getOrderCode());
        assertThat(result.amount()).isEqualTo(savedOrder.getAmount());
    }

    @DisplayName("미등록 상품은 상품 없음 예외가 발생하고 주문을 저장하지 않는다")
    @Test
    void rejectsUnknownProductWithoutSaving() {
        // given
        String productCode = "UNKNOWN_PRODUCT";
        given(productRepository.findByProductCode(productCode)).willReturn(Optional.empty());

        // when & then
        assertThatThrownBy(() -> orderService.createOrder(productCode, 1L))
                .isInstanceOfSatisfying(ProductException.class, exception -> assertThat(exception.getErrorCode())
                        .isEqualTo(ProductErrorCode.PRODUCT_NOT_FOUND));
        verifyNoInteractions(orderRepository);
    }
}
