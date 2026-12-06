package ounlog.order.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import org.springframework.http.ResponseEntity;
import org.springframework.security.oauth2.jwt.Jwt;
import ounlog.common.exception.ApiErrorResponse;
import ounlog.order.controller.request.CreateOrderRequest;
import ounlog.order.controller.response.CreateOrderResponse;

public interface OrderApi {

    @Operation(
            summary = "주문 생성",
            description = "로그인한 회원의 결제 대기 주문을 생성합니다. 주문 금액은 서버가 조회한 상품 가격으로 확정합니다.",
            security = @SecurityRequirement(name = "bearerAuth"))
    @ApiResponses({
        @ApiResponse(
                responseCode = "201",
                description = "주문 생성 성공",
                content = @Content(schema = @Schema(implementation = CreateOrderResponse.class))),
        @ApiResponse(
                responseCode = "400",
                description = "잘못된 요청 본문 또는 누락된 상품 코드",
                content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
        @ApiResponse(
                responseCode = "401",
                description = "인증 실패",
                content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
        @ApiResponse(
                responseCode = "404",
                description = "등록된 상품 없음",
                content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    ResponseEntity<CreateOrderResponse> createOrder(@Parameter(hidden = true) Jwt jwt, CreateOrderRequest request);
}
