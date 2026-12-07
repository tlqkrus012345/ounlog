package ounlog.product.service.result;

import ounlog.product.entity.Product;

public record ProductInfo(String productCode, String productName, int price) {
    public static ProductInfo from(Product product) {
        return new ProductInfo(product.getProductCode(), product.getProductName(), product.getProductPrice());
    }
}
