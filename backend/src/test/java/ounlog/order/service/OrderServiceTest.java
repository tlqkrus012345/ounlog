package ounlog.order.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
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

@ExtendWith(MockitoExtension.class)
class OrderServiceTest {

    private static final TossPaymentProperties.Keys TEST_KEYS =
            new TossPaymentProperties.Keys("test_gck_fixture", "test_gsk_fixture");
    private static final TossPaymentProperties.Keys LIVE_KEYS =
            new TossPaymentProperties.Keys("live_gck_fixture", "live_gsk_fixture");

    @Mock
    OrderRepository orderRepository;

    @Mock
    ProductRepository productRepository;

    OrderService orderService;

    @BeforeEach
    void setUp() {
        orderService = new OrderService(
                productRepository, orderRepository, new TossPaymentProperties(TEST_KEYS, LIVE_KEYS, Set.of(1L)));
    }

    @DisplayName("상품 가격과 결제 모드를 주문에 저장하고 해당 모드의 공개 키를 반환한다")
    @ParameterizedTest
    @EnumSource(PaymentMode.class)
    void createsOrderUsingStoredProductPrice(PaymentMode mode) {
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
        CreateOrderResult result = orderService.createOrder(productCode, memberId, mode == PaymentMode.TEST);

        // then
        ArgumentCaptor<Order> orderCaptor = ArgumentCaptor.forClass(Order.class);
        verify(orderRepository).save(orderCaptor.capture());
        Order savedOrder = orderCaptor.getValue();
        assertThat(savedOrder.getMemberId()).isEqualTo(memberId);
        assertThat(savedOrder.getProductId()).isEqualTo(10L);
        assertThat(savedOrder.getProductName()).isEqualTo("이용권");
        assertThat(savedOrder.getProductPrice()).isEqualTo(productPrice);
        assertThat(savedOrder.getAmount()).isEqualTo(productPrice);
        assertThat(savedOrder.getPaymentMode()).isEqualTo(mode);
        assertThat(result.orderCode()).isNotBlank().isEqualTo(savedOrder.getOrderCode());
        assertThat(result.amount()).isEqualTo(savedOrder.getAmount());
        assertThat(result.clientKey()).isEqualTo(mode == PaymentMode.TEST ? TEST_KEYS.clientKey() : LIVE_KEYS.clientKey());
    }

    @DisplayName("미등록 상품은 상품 없음 예외가 발생하고 주문을 저장하지 않는다")
    @Test
    void rejectsUnknownProductWithoutSaving() {
        // given
        String productCode = "UNKNOWN_PRODUCT";
        given(productRepository.findByProductCode(productCode)).willReturn(Optional.empty());

        // when & then
        assertThatThrownBy(() -> orderService.createOrder(productCode, 1L, false))
                .isInstanceOfSatisfying(ProductException.class, exception -> assertThat(exception.getErrorCode())
                        .isEqualTo(ProductErrorCode.PRODUCT_NOT_FOUND));
        verifyNoInteractions(orderRepository);
    }

    @DisplayName("허용 목록에 없는 회원의 테스트 주문 요청을 거절한다")
    @Test
    void rejectsTestPaymentForOtherMembers() {
        assertThatThrownBy(() -> orderService.createOrder("TEST_PASS", 2L, true))
                .isInstanceOfSatisfying(OrderException.class, exception -> assertThat(exception.getErrorCode())
                        .isEqualTo(OrderErrorCode.TEST_PAYMENT_FORBIDDEN));
        verifyNoInteractions(orderRepository);
    }

    @DisplayName("라이브 클라이언트 키나 시크릿 키가 비어 있으면 주문을 저장하지 않는다")
    @ParameterizedTest
    @MethodSource("incompleteLiveKeys")
    void rejectsLivePaymentWithoutBothKeys(TossPaymentProperties.Keys liveKeys) {
        var service = new OrderService(
                productRepository, orderRepository, new TossPaymentProperties(TEST_KEYS, liveKeys, Set.of(1L)));

        assertThatThrownBy(() -> service.createOrder("TEST_PASS", 1L, false))
                .isInstanceOfSatisfying(OrderException.class, exception -> assertThat(exception.getErrorCode())
                        .isEqualTo(OrderErrorCode.PAYMENT_MODE_UNAVAILABLE));
        verifyNoInteractions(orderRepository);
    }

    private static Stream<TossPaymentProperties.Keys> incompleteLiveKeys() {
        return Stream.of(
                new TossPaymentProperties.Keys("", ""),
                new TossPaymentProperties.Keys("", LIVE_KEYS.secretKey()),
                new TossPaymentProperties.Keys(LIVE_KEYS.clientKey(), ""));
    }
}
