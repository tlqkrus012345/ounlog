package ounlog.product.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import org.springframework.http.ResponseEntity;
import ounlog.common.exception.ApiErrorResponse;
import ounlog.product.controller.response.GetProductsResponse;

public interface ProductApi {

    @Operation(
            summary = "상품 목록 조회",
            description = "로그인한 회원에게 상품 목록을 반환합니다. 등록된 상품이 없으면 productsInfo는 빈 배열입니다.",
            security = @SecurityRequirement(name = "bearerAuth"))
    @ApiResponses({
        @ApiResponse(
                responseCode = "200",
                description = "상품 목록 조회 성공",
                content = @Content(schema = @Schema(implementation = GetProductsResponse.class))),
        @ApiResponse(
                responseCode = "401",
                description = "인증 실패",
                content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    ResponseEntity<GetProductsResponse> getProducts();
}
