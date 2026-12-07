package ounlog.product.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import ounlog.product.repository.ProductRepository;
import ounlog.product.service.result.GetProductsResult;
import ounlog.product.service.result.ProductInfo;

@RequiredArgsConstructor
@Service
public class ProductService {

    private final ProductRepository productRepository;

    public GetProductsResult getProducts() {
        return new GetProductsResult(
                productRepository.findAll().stream().map(ProductInfo::from).toList());
    }
}
