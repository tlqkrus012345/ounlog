package ounlog.payment.controller;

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
import ounlog.payment.controller.request.ConfirmPaymentRequest;
import ounlog.payment.controller.response.ConfirmPaymentResponse;

public interface PaymentApi {

    @Operation(
            summary = "결제 승인 및 결과 확인",
            description = "회원 주문의 결제 승인을 처리합니다. 같은 결제를 다시 요청하면 기존 결제 결과를 확인할 수 있습니다.",
            security = @SecurityRequirement(name = "bearerAuth"))
    @ApiResponses({
        @ApiResponse(
                responseCode = "200",
                description = "결제 결과 확정 (PAID 또는 FAILED)",
                content = @Content(schema = @Schema(implementation = ConfirmPaymentResponse.class))),
        @ApiResponse(
                responseCode = "202",
                description = "결제 결과 미확정 (PENDING)",
                content = @Content(schema = @Schema(implementation = ConfirmPaymentResponse.class))),
        @ApiResponse(
                responseCode = "400",
                description = "잘못된 요청 본문 또는 주문 금액 불일치",
                content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
        @ApiResponse(
                responseCode = "401",
                description = "인증 실패",
                content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
        @ApiResponse(
                responseCode = "404",
                description = "회원의 주문을 찾을 수 없음",
                content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
        @ApiResponse(
                responseCode = "409",
                description = "결제 상태 또는 키 충돌",
                content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
        @ApiResponse(
                responseCode = "503",
                description = "결제 제공자의 응답을 검증할 수 없음",
                content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    ResponseEntity<ConfirmPaymentResponse> confirmPayment(
            @Parameter(hidden = true) Jwt jwt, ConfirmPaymentRequest request);
}
