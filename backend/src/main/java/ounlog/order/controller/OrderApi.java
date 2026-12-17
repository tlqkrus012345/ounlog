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
            description = "서버가 상품 가격과 결제 모드를 확정하고 해당 모드의 공개 클라이언트 키를 반환합니다. "
                    + "기본 모드는 LIVE이며, 허용된 회원은 testPayment 값을 true로 지정해 TEST 주문을 생성할 수 있습니다.",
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
                responseCode = "403",
                description = "테스트 결제 권한 없음",
                content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
        @ApiResponse(
                responseCode = "404",
                description = "등록된 상품 없음",
                content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
        @ApiResponse(
                responseCode = "503",
                description = "선택한 모드의 결제 키 설정이 비어 있음",
                content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    ResponseEntity<CreateOrderResponse> createOrder(@Parameter(hidden = true) Jwt jwt, CreateOrderRequest request);
}
