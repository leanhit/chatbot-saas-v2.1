package com.chatbot.core.payment.transaction.controller;

import com.chatbot.core.payment.transaction.dto.DepositRequest;
import com.chatbot.core.payment.transaction.dto.DepositResponse;
import com.chatbot.core.payment.transaction.dto.PaymentSimulationRequest;
import com.chatbot.core.payment.transaction.dto.PaymentStatusResponse;
import com.chatbot.core.payment.transaction.dto.PaymentReasonRequest;
import com.chatbot.core.payment.transaction.service.PaymentCancellationService;
import com.chatbot.core.payment.transaction.service.PaymentContextService;
import com.chatbot.core.payment.transaction.service.PaymentRefundService;
import com.chatbot.core.payment.transaction.service.PaymentRetryService;
import com.chatbot.core.payment.transaction.service.SimplePaymentService;
import com.chatbot.core.tenant.service.TenantPermissionValidator;
import com.chatbot.core.tenant.exception.InsufficientPermissionException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import jakarta.servlet.http.HttpServletRequest;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.chatbot.core.payment.transaction.service.PaymentSseService;
import org.springframework.http.MediaType;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import com.chatbot.shared.utils.DateUtils;
import com.chatbot.shared.dto.ApiResponse;
import jakarta.validation.Valid;

@RestController
@RequestMapping({"/api/payment", "/api/simple-payment"})
@RequiredArgsConstructor
@Slf4j
@Tag(name = "Payment Transaction", description = "Payment transaction management")
public class SimplePaymentController {

    private final SimplePaymentService simplePaymentService;
    private final PaymentSseService paymentSseService;
    private final PaymentContextService paymentContextService;
    private final PaymentCancellationService paymentCancellationService;
    private final PaymentRefundService paymentRefundService;
    private final PaymentRetryService paymentRetryService;
    private final TenantPermissionValidator tenantPermissionValidator;

    /**
     * Tạo yêu cầu nạp tiền mới (OWNER only)
     */
    @PostMapping("/deposit")
    @Operation(
        summary = "Create deposit request",
        description = "Create a new deposit request with QR code for bank transfer (OWNER only)"
    )
    public ResponseEntity<ApiResponse<DepositResponse>> createDeposit(
            @Valid @RequestBody DepositRequest request,
            @AuthenticationPrincipal UserDetails userDetails,
            HttpServletRequest httpRequest) {

        if (userDetails == null) {
            log.warn("❌ Unauthorized deposit request: missing user details");
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(ApiResponse.error("Unauthorized: User authentication required"));
        }

        log.info("📱 Creating deposit request for user: {}", userDetails.getUsername());

        try {
            // Extract user ID and tenant ID from user details
            Long userId = paymentContextService.extractUserId(userDetails);
            Long tenantId = paymentContextService.extractTenantId(httpRequest);

            paymentContextService.validateTenantAccess(userId, tenantId);

            // Check if user is OWNER of the tenant
            String userEmail = userDetails.getUsername();
            if (!tenantPermissionValidator.isOwner(tenantId, userEmail)) {
                throw new InsufficientPermissionException("Only OWNER can create deposits");
            }

            DepositResponse response = simplePaymentService.createDeposit(request, userId, tenantId);

            log.info("✅ Deposit request created: {}", response.getReferenceCode());
            return ResponseEntity.ok(ApiResponse.success(response));

        } catch (Exception e) {
            log.error("❌ Failed to create deposit request: {}", e.getMessage(), e);
            Map<String, String> error = new HashMap<>();
            error.put("error", "Failed to create deposit request");
            return ResponseEntity.badRequest().body(ApiResponse.error(String.valueOf(error.get("error"))));
        }
    }

    /**
     * Kiểm tra trạng thái thanh toán
     */
    @GetMapping("/status/{referenceCode}")
    @Operation(
        summary = "Check payment status",
        description = "Check the status of a payment by reference code"
    )
    public ResponseEntity<ApiResponse<PaymentStatusResponse>> checkPaymentStatus(@PathVariable String referenceCode) {

        log.info("🔍 Checking payment status: {}", referenceCode);

        try {
            PaymentStatusResponse response = simplePaymentService.checkPaymentStatus(referenceCode);
            response.withFormattedDates();
            return ResponseEntity.ok(ApiResponse.success(response));

        } catch (Exception e) {
            log.error("❌ Failed to check payment status: {}", e.getMessage(), e);
            return ResponseEntity.badRequest().build();
        }
    }

    /**
     * Lấy danh sách thanh toán của user
     */
    @GetMapping("/history")
    @Operation(
        summary = "Get payment history",
        description = "Get all payments for the current user"
    )
    public ResponseEntity<ApiResponse<List<PaymentStatusResponse>>> getPaymentHistory(
            @AuthenticationPrincipal UserDetails userDetails,
            HttpServletRequest httpRequest) {

        if (userDetails == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        try {
            Long userId = paymentContextService.extractUserId(userDetails);
            Long tenantId = paymentContextService.extractTenantId(httpRequest);

            paymentContextService.validateTenantAccess(userId, tenantId);

            List<PaymentStatusResponse> payments = simplePaymentService.getUserPayments(userId, tenantId);
            payments.forEach(PaymentStatusResponse::withFormattedDates);
            return ResponseEntity.ok(ApiResponse.success(payments));

        } catch (Exception e) {
            log.error("❌ Failed to get payment history: {}", e.getMessage(), e);
            return ResponseEntity.badRequest().build();
        }
    }

    /**
     * Health check
     */
    @GetMapping("/health")
    @Operation(
        summary = "Health check",
        description = "Check if payment service is healthy"
    )
    public ResponseEntity<ApiResponse<Map<String, Object>>> healthCheck() {
        
        Map<String, Object> health = Map.of(
            "status", "healthy",
            "service", "payment-transaction",
            "timestamp", com.chatbot.shared.utils.DateUtils.nowUtcLocalDateTime()
        );

        return ResponseEntity.ok(ApiResponse.success(health));
    }

    private static final Map<String, String> BANK_INFO_STORE = new java.util.concurrent.ConcurrentHashMap<>(Map.of(
        "bankName", "Vietcombank",
        "accountNumber", "1234567890",
        "accountName", "CHATBOT SaaS",
        "branch", "Ho Chi Minh City"
    ));

    /**
     * Get bank information for deposit
     */
    @GetMapping("/bank-info")
    @Operation(
        summary = "Get bank information",
        description = "Get bank account information for deposit"
    )
    public ResponseEntity<ApiResponse<Map<String, String>>> getBankInfo() {
        log.info("🏦 Fetching bank information");
        return ResponseEntity.ok(ApiResponse.success(BANK_INFO_STORE));
    }

    /**
     * Update bank information - Admin only
     */
    @PutMapping("/admin/bank-info")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(
        summary = "Update bank information (Admin)",
        description = "Update bank account information for deposit - Admin only"
    )
    public ResponseEntity<ApiResponse<Map<String, String>>> updateBankInfo(@RequestBody Map<String, String> newBankInfo) {
        log.info("🏦 Updating bank information: {}", newBankInfo);
        if (newBankInfo != null) {
            BANK_INFO_STORE.putAll(newBankInfo);
        }
        return ResponseEntity.ok(ApiResponse.success(BANK_INFO_STORE));
    }

    /**
     * Debug endpoint to check current user and tenant context
     */
    @GetMapping("/debug/context")
    @Operation(
        summary = "Debug user and tenant context",
        description = "Check current authentication and tenant context for debugging"
    )
    public Object debugContext(
            @AuthenticationPrincipal UserDetails userDetails,
            HttpServletRequest httpRequest) {
        
        Map<String, Object> debug = new HashMap<>();
        
        if (userDetails == null) {
            return com.chatbot.shared.dto.ErrorResponse.fromMessage("Unauthorized: User authentication required");
        }

        try {
            Long userId = paymentContextService.extractUserId(userDetails);
            Long tenantId = paymentContextService.extractTenantId(httpRequest);
            
            debug.put("authenticatedUser", userDetails.getUsername());
            debug.put("extractedUserId", userId);
            debug.put("requestedTenantId", tenantId);
            debug.put("hasTenant", tenantId != null);
            
        } catch (Exception e) {
            debug.put("error", e.getMessage());
        }
        
        return debug;
    }

    /**
     * Cancel payment (OWNER only)
     */
    @PostMapping("/cancel/{referenceCode}")
    @Operation(
        summary = "Cancel payment",
        description = "Cancel a pending payment before it expires (OWNER only)"
    )
    public ResponseEntity<ApiResponse<String>> cancelPayment(
            @PathVariable String referenceCode,
            @RequestBody PaymentReasonRequest request,
            @AuthenticationPrincipal UserDetails userDetails,
            HttpServletRequest httpRequest) {

        if (userDetails == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(ApiResponse.error("Request failed", "Unauthorized"));
        }

        log.info("🚫 User cancelling payment: {}", referenceCode);

        try {
            Long userId = paymentContextService.extractUserId(userDetails);
            Long tenantId = paymentContextService.extractTenantId(httpRequest);
            String reason = request.reasonPresent()
                    ? request.reason()
                    : "User requested cancellation";

            // Check if user is OWNER of the tenant
            String userEmail = userDetails.getUsername();
            if (!tenantPermissionValidator.isOwner(tenantId, userEmail)) {
                throw new InsufficientPermissionException("Only OWNER can cancel payments");
            }

            com.chatbot.core.payment.transaction.model.SimplePayment payment =
                simplePaymentService.getPaymentByReference(referenceCode);

            // Security check: user can only cancel their own payments
            if (!payment.getUserId().equals(userId)) {
                return ResponseEntity.status(HttpStatus.FORBIDDEN).body(ApiResponse.error("Request failed", "You can only cancel your own payments"));
            }

            paymentCancellationService.cancelPayment(referenceCode, reason);

            return ResponseEntity.ok(ApiResponse.success("Payment cancelled successfully"));

        } catch (Exception e) {
            log.error("❌ Failed to cancel payment {}: {}", referenceCode, e.getMessage());
            return ResponseEntity.badRequest().body(ApiResponse.error("Request failed", "Failed to cancel payment"));
        }
    }

    /**
     * Refund payment (admin only)
     */
    @PostMapping("/admin/refund/{referenceCode}")
    @PreAuthorize("hasRole('SYSTEM_ADMIN')")
    @Operation(
        summary = "Refund payment (admin)",
        description = "Refund a completed payment (Admin only)"
    )
    public ResponseEntity<ApiResponse<String>> refundPayment(
            @PathVariable String referenceCode,
            @RequestBody PaymentReasonRequest request,
            @AuthenticationPrincipal UserDetails userDetails) {
        
        log.info("💰 Admin refunding payment: {}", referenceCode);
        
        try {
            Long adminUserId = paymentContextService.extractUserId(userDetails);
            String reason = request.reasonPresent() ? request.reason() : "Admin refund";
            
            paymentRefundService.refundPayment(referenceCode, reason, adminUserId);
            
            return ResponseEntity.ok(ApiResponse.success("Payment refunded successfully"));
            
        } catch (Exception e) {
            log.error("❌ Failed to refund payment {}: {}", referenceCode, e.getMessage());
            return ResponseEntity.badRequest().body(ApiResponse.error("Request failed", "Failed to refund payment"));
        }
    }

    /**
     * Retry failed payment (OWNER only)
     */
    @PostMapping("/retry/{referenceCode}")
    @Operation(
        summary = "Retry payment",
        description = "Retry a failed or expired payment (OWNER only)"
    )
    public ResponseEntity<ApiResponse<DepositResponse>> retryPayment(
            @PathVariable String referenceCode,
            @AuthenticationPrincipal UserDetails userDetails,
            HttpServletRequest httpRequest) {

        if (userDetails == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(ApiResponse.error("Unauthorized"));
        }

        log.info("🔄 Retrying payment: {}", referenceCode);

        try {
            Long userId = paymentContextService.extractUserId(userDetails);
            Long tenantId = paymentContextService.extractTenantId(httpRequest);

            // Check if user is OWNER of the tenant
            String userEmail = userDetails.getUsername();
            if (!tenantPermissionValidator.isOwner(tenantId, userEmail)) {
                throw new InsufficientPermissionException("Only OWNER can retry payments");
            }

            DepositResponse response = paymentRetryService.retryPayment(referenceCode, userId, tenantId);

            return ResponseEntity.ok(ApiResponse.success(response));

        } catch (Exception e) {
            log.error("❌ Failed to retry payment {}: {}", referenceCode, e.getMessage());
            Map<String, String> error = new HashMap<>();
            error.put("error", "Failed to retry payment");
            return ResponseEntity.badRequest().body(ApiResponse.error(String.valueOf(error.get("error"))));
        }
    }

    /**
     * Check deposit limits for free packages
     */
    @GetMapping("/deposit-limits")
    @Operation(
        summary = "Check deposit limits",
        description = "Check current deposit limits for free packages"
    )
    public ResponseEntity<ApiResponse<Map<String, Object>>> checkDepositLimits(
            @AuthenticationPrincipal UserDetails userDetails,
            HttpServletRequest httpRequest) {

        if (userDetails == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(ApiResponse.error("Unauthorized"));
        }
        
        try {
            Long userId = paymentContextService.extractUserId(userDetails);
            Long tenantId = paymentContextService.extractTenantId(httpRequest);
            
            paymentContextService.validateTenantAccess(userId, tenantId);
            
            log.info("🔍 [DEPOSIT LIMITS] Checking limits for user: {}, tenant: {}", userId, tenantId);
            
            Map<String, Object> limits = simplePaymentService.getCurrentDepositLimits(userId, tenantId);
            
            return ResponseEntity.ok(ApiResponse.success(limits));
            
        } catch (Exception e) {
            log.error("❌ [DEPOSIT LIMITS] Error checking limits: {}", e.getMessage(), e);
            
            Map<String, Object> error = new HashMap<>();
            error.put("error", "Failed to check deposit limits");
            error.put("timestamp", com.chatbot.shared.utils.DateUtils.nowUtcLocalDateTime());
            
            return ResponseEntity.badRequest().body(ApiResponse.error(String.valueOf(error.get("error"))));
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
    public SseEmitter subscribePaymentEvents(@PathVariable String referenceCode) {
        log.info("📶 SSE subscription for payment: {}", referenceCode);
        return paymentSseService.subscribe(referenceCode);
    }

    /**
     * Simulate bank payment for testing purposes.
     */
    @PostMapping({"/test/simulate-payment", "/simulate-payment"})
    @PreAuthorize("hasRole('SYSTEM_ADMIN')")
    @Operation(
        summary = "Simulate bank payment",
        description = "Simulate bank transfer payment completion for testing purposes (SYSTEM_ADMIN only)"
    )
    public ResponseEntity<ApiResponse<Map<String, Object>>> simulatePayment(
            @RequestBody PaymentSimulationRequest request) {
        log.info("🧪 Simulating bank payment for request: {}", request);
        try {
            String referenceCode = request.referenceCode();
            if (referenceCode == null || referenceCode.trim().isEmpty()) {
                Map<String, String> error = new HashMap<>();
                error.put("error", "referenceCode is required");
                return ResponseEntity.badRequest().body(ApiResponse.error(String.valueOf(error.get("error"))));
            }

            String bankTxId = "SIM" + System.currentTimeMillis();
            simplePaymentService.completePayment(referenceCode, bankTxId);

            PaymentStatusResponse response = simplePaymentService.checkPaymentStatus(referenceCode);
            response.withFormattedDates();

            log.info("✅ Bank payment simulated successfully for: {}", referenceCode);
            return ResponseEntity.ok(ApiResponse.success(Map.of(
                "status", "success",
                "message", "Payment simulated successfully",
                "referenceCode", referenceCode,
                "bankTransactionId", bankTxId,
                "payment", response
            )));

        } catch (Exception e) {
            log.error("❌ Failed to simulate payment: {}", e.getMessage(), e);
            Map<String, String> error = new HashMap<>();
            error.put("error", "Simulation failed");
            return ResponseEntity.badRequest().body(ApiResponse.error(String.valueOf(error.get("error"))));
        }
    }
}
