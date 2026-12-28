package com.chatbot.core.payment.transaction.controller;

import com.chatbot.core.payment.transaction.dto.DepositRequest;
import com.chatbot.core.payment.transaction.dto.DepositResponse;
import com.chatbot.core.payment.transaction.dto.PaymentStatusResponse;
import com.chatbot.core.payment.transaction.service.PaymentSseService;
import com.chatbot.core.payment.transaction.service.SimplePaymentService;
import com.chatbot.core.payment.transaction.exception.PaymentNotFoundException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import com.chatbot.shared.dto.ApiResponse;
import jakarta.validation.Valid;
import com.chatbot.core.payment.transaction.service.PaymentContextService;
import com.chatbot.core.kernel.tenant.TenantPermissionValidator;
import com.chatbot.core.kernel.tenant.exception.InsufficientPermissionException;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Autowired;

@RestController
@RequestMapping({"/api/public/payment", "/api/public/simple-payment"})
@RequiredArgsConstructor
@Slf4j
@Tag(name = "Public Payment", description = "Public payment endpoints (no auth)")
public class PublicSimplePaymentController {

    private final SimplePaymentService simplePaymentService;
    private final PaymentSseService paymentSseService;
    @Autowired
    private PaymentContextService paymentContextService;
    @Autowired
    private TenantPermissionValidator tenantPermissionValidator;

    /**
     * Public health check - no authentication required
     */
    @GetMapping("/health")
    @Operation(
        summary = "Health check (public)",
        description = "Check if payment service is healthy - no authentication required"
    )
    public ResponseEntity<ApiResponse<Map<String, Object>>> healthCheck() {
        Map<String, Object> health = Map.of(
            "status", "healthy",
            "service", "payment-transaction",
            "timestamp", com.chatbot.shared.utils.DateUtils.nowUtcLocalDateTime()
        );
        return ResponseEntity.ok(ApiResponse.success(health));
    }

    /**
     * Public check payment status
     */
    @GetMapping("/status/{referenceCode}")
    @Operation(
        summary = "Check payment status (public)",
        description = "Check the status of a payment by reference code - no authentication required"
    )
    public ResponseEntity<ApiResponse<PaymentStatusResponse>> checkPaymentStatus(@PathVariable String referenceCode) {
        log.info("🔍 Checking public payment status: {}", referenceCode);
        try {
            PaymentStatusResponse response = simplePaymentService.checkPaymentStatus(referenceCode);
            PaymentStatusResponse publicResponse = new PaymentStatusResponse();
            publicResponse.setReferenceCode(response.getReferenceCode());
            publicResponse.setStatus(response.getStatus());
            publicResponse.setCreatedAt(response.getCreatedAt());
            publicResponse.setCompletedAt(response.getCompletedAt());
            publicResponse.setExpiresAt(response.getExpiresAt());
            publicResponse.withFormattedDates();
            return ResponseEntity.ok(ApiResponse.success(publicResponse));
        } catch (PaymentNotFoundException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(ApiResponse.error("Invalid payment reference"));
        } catch (Exception e) {
            log.error("Failed to check public payment status: {}", referenceCode, e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(ApiResponse.error("Failed to check payment status"));
        }
    }

    /**
     * Subscribe to SSE payment status updates for reference code
     */
    @GetMapping(value = "/events/{referenceCode}", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    @Operation(
        summary = "SSE Payment Status Stream",
        description = "Subscribe to live payment status updates using Server-Sent Events (SSE)"
    )
    public ResponseEntity<?> subscribePaymentEvents(
            @PathVariable String referenceCode,
            HttpServletRequest httpRequest) {
        log.info("📶 Public SSE subscription for payment: {}", referenceCode);
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()
                || "anonymousUser".equals(authentication.getPrincipal())) {
            return sseError(HttpStatus.UNAUTHORIZED, "Unauthorized");
        }
        try {
            Long userId = paymentContextService.extractUserId(authentication.getName());
            Long tenantId = paymentContextService.extractTenantId(httpRequest);
            paymentContextService.validateTenantAccess(userId, tenantId);
            com.chatbot.core.payment.transaction.model.SimplePayment payment =
                simplePaymentService.getPaymentByReferenceAndTenant(referenceCode, tenantId);
            if (!payment.getUserId().equals(userId)) {
                return sseError(HttpStatus.FORBIDDEN, "Payment does not belong to this user");
            }
            return ResponseEntity.ok()
                .contentType(MediaType.TEXT_EVENT_STREAM)
                .body(paymentSseService.subscribe(referenceCode));
        } catch (InsufficientPermissionException e) {
            return sseError(HttpStatus.FORBIDDEN, e.getMessage());
        } catch (PaymentNotFoundException e) {
            return sseError(HttpStatus.NOT_FOUND, "Payment not found");
        } catch (IllegalArgumentException e) {
            return sseError(HttpStatus.BAD_REQUEST, e.getMessage());
        } catch (Exception e) {
            log.error("Failed to subscribe to public payment events for reference {}", referenceCode, e);
            return sseError(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to subscribe to payment events");
        }
    }

    private ResponseEntity<ApiResponse<Void>> sseError(HttpStatus status, String message) {
        return ResponseEntity.status(status)
            .contentType(MediaType.APPLICATION_JSON)
            .body(ApiResponse.error(message));
    }

    /**
     * Public create deposit request
     */
    @PostMapping("/deposit")
    @Operation(
        summary = "Create deposit request (public)",
        description = "Create a new deposit request"
    )
    public ResponseEntity<ApiResponse<DepositResponse>> createDeposit(
            @Valid @RequestBody DepositRequest request,
            HttpServletRequest httpRequest) {
        log.info("📱 Creating public deposit request: {} VND", request.amount());
        try {
            Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
            if (authentication == null || !authentication.isAuthenticated()
                    || "anonymousUser".equals(authentication.getPrincipal())) {
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(ApiResponse.error("Unauthorized"));
            }
            Long userId = paymentContextService.extractUserId(authentication.getName());
            Long tenantId = paymentContextService.extractTenantId(httpRequest);
            paymentContextService.validateTenantAccess(userId, tenantId);
            if (!tenantPermissionValidator.isOwner(tenantId, authentication.getName())) {
                throw new InsufficientPermissionException("Only OWNER can create deposits");
            }
            return ResponseEntity.ok(ApiResponse.success(
                simplePaymentService.createDeposit(request, userId, tenantId)));
        } catch (InsufficientPermissionException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(ApiResponse.error(e.getMessage()));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(ApiResponse.error(e.getMessage()));
        } catch (Exception e) {
            log.error("Failed to create public deposit request", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(ApiResponse.error("Failed to create deposit request"));
        }
    }

    /**
     * Payment history for authenticated user
     */
    @GetMapping("/history")
    @Operation(
        summary = "Get payment history",
        description = "Get payment history for authenticated user"
    )
    public ResponseEntity<ApiResponse<List<PaymentStatusResponse>>> getPaymentHistory(
            HttpServletRequest httpRequest) {
        try {
            Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
            if (authentication == null || !authentication.isAuthenticated()
                    || "anonymousUser".equals(authentication.getPrincipal())) {
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(ApiResponse.error("Unauthorized"));
            }
            Long userId = paymentContextService.extractUserId(authentication.getName());
            Long tenantId = paymentContextService.extractTenantId(httpRequest);
            paymentContextService.validateTenantAccess(userId, tenantId);
            List<PaymentStatusResponse> payments = simplePaymentService.getUserPayments(userId, tenantId);
            payments.forEach(PaymentStatusResponse::withFormattedDates);
            return ResponseEntity.ok(ApiResponse.success(payments));
        } catch (InsufficientPermissionException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(ApiResponse.error(e.getMessage()));
        } catch (Exception e) {
            log.error("Failed to get public payment history", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(ApiResponse.error("Failed to get payment history"));
        }
    }

}
