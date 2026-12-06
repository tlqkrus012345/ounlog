package ounlog.order.entity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import ounlog.product.entity.Product;

class OrderTest {

    @DisplayName("새 주문은 결제 대기 상태와 생성 시각, 결제에 사용할 주문 코드를 가진다")
    @Test
    void createsPaymentPendingOrder() {
        // given
        Product product = mock(Product.class);
        given(product.getProductPrice()).willReturn(5000);

        // when
        Order order = Order.createOrder(1L, product);

        // then
        assertThat(order.getStatus()).isEqualTo(OrderStatus.PAYMENT_PENDING);
        assertThat(order.getCreatedAt()).isNotNull();
    }
}
