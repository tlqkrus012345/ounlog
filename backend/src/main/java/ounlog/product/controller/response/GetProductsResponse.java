package ounlog.product.controller.response;

import java.util.List;
import ounlog.product.service.result.GetProductsResult;
import ounlog.product.service.result.ProductInfo;

public record GetProductsResponse(List<ProductInfo> productsInfo) {
    public static GetProductsResponse from(GetProductsResult result) {
        return new GetProductsResponse(result.productsInfo());
    }
}
