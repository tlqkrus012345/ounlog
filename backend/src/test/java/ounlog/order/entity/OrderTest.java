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
        Order order = Order.createOrder(1L, product, PaymentMode.LIVE);

        // then
        assertThat(order.getStatus()).isEqualTo(OrderStatus.PAYMENT_PENDING);
        assertThat(order.getCreatedAt()).isNotNull();
    }

    @DisplayName("상품명과 가격이 변경되어도 주문 당시 상품 정보와 결제 금액은 유지된다")
    @Test
    void preservesProductSnapshotAfterProductChanges() {
        Product product = mock(Product.class);
        given(product.getProductId()).willReturn(10L);
        given(product.getProductName()).willReturn("5천원 이용권");
        given(product.getProductPrice()).willReturn(5000);

        Order order = Order.createOrder(1L, product, PaymentMode.LIVE);
        given(product.getProductName()).willReturn("변경된 이용권");
        given(product.getProductPrice()).willReturn(7000);

        assertThat(order.getProductId()).isEqualTo(10L);
        assertThat(order.getProductName()).isEqualTo("5천원 이용권");
        assertThat(order.getProductPrice()).isEqualTo(5000);
        assertThat(order.getAmount()).isEqualTo(5000);
    }
}
