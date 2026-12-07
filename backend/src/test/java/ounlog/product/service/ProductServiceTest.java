package ounlog.product.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;

import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ounlog.product.entity.Product;
import ounlog.product.repository.ProductRepository;
import ounlog.product.service.result.GetProductsResult;
import ounlog.product.service.result.ProductInfo;

@ExtendWith(MockitoExtension.class)
class ProductServiceTest {

    @Mock
    ProductRepository productRepository;

    @InjectMocks
    ProductService productService;

    @DisplayName("등록된 상품의 코드, 이름, 가격을 목록으로 반환한다")
    @Test
    void returnsProductDetails() {
        // given
        Product product = mock(Product.class);
        given(product.getProductCode()).willReturn("PASS_5000");
        given(product.getProductName()).willReturn("5천원 이용권");
        given(product.getProductPrice()).willReturn(5000);
        given(productRepository.findAll()).willReturn(List.of(product));

        // when
        GetProductsResult result = productService.getProducts();

        // then
        assertThat(result.productsInfo()).containsExactly(new ProductInfo("PASS_5000", "5천원 이용권", 5000));
    }

    @DisplayName("등록된 상품이 없으면 빈 목록을 반환한다")
    @Test
    void returnsEmptyListWithoutProducts() {
        // given
        given(productRepository.findAll()).willReturn(List.of());

        // when
        GetProductsResult result = productService.getProducts();

        // then
        assertThat(result.productsInfo()).isEmpty();
    }
}
