package ounlog.product.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ounlog.product.controller.response.GetProductsResponse;
import ounlog.product.service.ProductService;

@RequiredArgsConstructor
@RequestMapping("/v1/products")
@RestController
public class ProductController implements ProductApi {

    private final ProductService productService;

    @Override
    @GetMapping
    public ResponseEntity<GetProductsResponse> getProducts() {
        return ResponseEntity.ok(GetProductsResponse.from(productService.getProducts()));
    }
}
