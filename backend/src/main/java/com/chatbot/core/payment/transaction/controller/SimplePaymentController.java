package com.chatbot.core.payment.transaction.controller;

import com.chatbot.core.payment.transaction.dto.DepositRequest;
import com.chatbot.core.payment.transaction.dto.DepositResponse;
import com.chatbot.core.payment.transaction.dto.PaymentSimulationRequest;
import com.chatbot.core.payment.transaction.dto.PaymentStatusResponse;
import com.chatbot.core.payment.transaction.dto.PaymentReasonRequest;
import com.chatbot.core.payment.transaction.exception.PaymentNotFoundException;
import com.chatbot.core.payment.transaction.service.PaymentCancellationService;
import com.chatbot.core.payment.transaction.service.PaymentContextService;
import com.chatbot.core.payment.transaction.service.PaymentRefundService;
import com.chatbot.core.payment.transaction.service.PaymentRetryService;
import com.chatbot.core.payment.transaction.service.SimplePaymentService;
import com.chatbot.core.kernel.tenant.TenantPermissionValidator;
import com.chatbot.core.kernel.tenant.exception.InsufficientPermissionException;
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
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.chatbot.core.payment.transaction.service.PaymentSseService;
import org.springframework.http.MediaType;
import com.chatbot.shared.dto.ApiResponse;
import jakarta.validation.Valid;
import com.chatbot.core.payment.transaction.port.PaymentGatewayPort;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.MethodArgumentNotValidException;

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
    @Autowired
    private PaymentGatewayPort paymentGatewayPort;
    @org.springframework.beans.factory.annotation.Value("${simplepayment.payment.simulation-enabled:false}")
    private boolean paymentSimulationEnabled;

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiResponse<Void>> handleInvalidRequest(
            MethodArgumentNotValidException exception) {
        return ResponseEntity.badRequest()
            .body(ApiResponse.error("Request validation failed"));
    }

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

        try {
            // Extract user ID and tenant ID from user details
            Long userId = paymentContextService.extractUserId(userDetails);
            Long tenantId = paymentContextService.extractTenantId(httpRequest);

            log.info("Creating deposit request for userId {} in tenant {}", userId, tenantId);
            paymentContextService.validateTenantAccess(userId, tenantId);

            // Check if user is OWNER of the tenant
            String userEmail = userDetails.getUsername();
            if (!tenantPermissionValidator.isOwner(tenantId, userEmail)) {
                throw new InsufficientPermissionException("Only OWNER can create deposits");
            }

            DepositResponse response = simplePaymentService.createDeposit(request, userId, tenantId);

            log.info("✅ Deposit request created: {}", response.getReferenceCode());
            return ResponseEntity.ok(ApiResponse.success(response));

        } catch (InsufficientPermissionException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(ApiResponse.error(e.getMessage()));
        } catch (PaymentNotFoundException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ApiResponse.error(e.getMessage()));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(ApiResponse.error(e.getMessage()));
        } catch (Exception e) {
            log.error("Failed to create deposit request", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(ApiResponse.error("Failed to create deposit request"));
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
    public ResponseEntity<ApiResponse<PaymentStatusResponse>> checkPaymentStatus(
            @PathVariable String referenceCode,
            @AuthenticationPrincipal UserDetails userDetails,
            HttpServletRequest httpRequest) {

        log.info("🔍 Checking payment status: {}", referenceCode);

        if (userDetails == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(ApiResponse.error("Unauthorized"));
        }

        try {
            Long userId = paymentContextService.extractUserId(userDetails);
            Long tenantId = paymentContextService.extractTenantId(httpRequest);
            paymentContextService.validateTenantAccess(userId, tenantId);
            com.chatbot.core.payment.transaction.model.SimplePayment payment =
                simplePaymentService.getPaymentByReferenceAndTenant(referenceCode, tenantId);
            if (!payment.getUserId().equals(userId)) {
                return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(ApiResponse.error("Payment does not belong to this user"));
            }
            PaymentStatusResponse response = simplePaymentService.checkPaymentStatus(referenceCode);
            response.withFormattedDates();
            return ResponseEntity.ok(ApiResponse.success(response));

        } catch (InsufficientPermissionException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(ApiResponse.error(e.getMessage()));
        } catch (PaymentNotFoundException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ApiResponse.error(e.getMessage()));
        } catch (Exception e) {
            log.error("Failed to check payment status for reference {}", referenceCode, e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(ApiResponse.error("Failed to check payment status"));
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
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(ApiResponse.error("Unauthorized"));
        }

        try {
            Long userId = paymentContextService.extractUserId(userDetails);
            Long tenantId = paymentContextService.extractTenantId(httpRequest);

            paymentContextService.validateTenantAccess(userId, tenantId);

            List<PaymentStatusResponse> payments = simplePaymentService.getUserPayments(userId, tenantId);
            payments.forEach(PaymentStatusResponse::withFormattedDates);
            return ResponseEntity.ok(ApiResponse.success(payments));

        } catch (InsufficientPermissionException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(ApiResponse.error(e.getMessage()));
        } catch (Exception e) {
            log.error("Failed to get payment history", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(ApiResponse.error("Failed to get payment history"));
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
        Map<String, String> bankInfo = new HashMap<>();
        PaymentGatewayPort.BankInfo bank = paymentGatewayPort.getBankInfo();
        bankInfo.put("bankName", bank.bankName());
        bankInfo.put("accountNumber", bank.accountNumber());
        bankInfo.put("accountName", bank.accountName());
        bankInfo.put("branch", bank.branch());
        return ResponseEntity.ok(ApiResponse.success(bankInfo));
    }

    /**
     * Debug endpoint to check current user and tenant context
     */
    @GetMapping("/debug/context")
    @Operation(
        summary = "Debug user and tenant context",
        description = "Check current authentication and tenant context for debugging"
    )
    public ResponseEntity<ApiResponse<Map<String, Object>>> debugContext(
            @AuthenticationPrincipal UserDetails userDetails,
            HttpServletRequest httpRequest) {
        if (userDetails == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(ApiResponse.error("Unauthorized"));
        }

        Map<String, Object> debug = new HashMap<>();

        try {
            Long userId = paymentContextService.extractUserId(userDetails);
            Long tenantId = paymentContextService.extractTenantId(httpRequest);
            paymentContextService.validateTenantAccess(userId, tenantId);
            
            debug.put("authenticatedUser", userDetails.getUsername());
            debug.put("extractedUserId", userId);
            debug.put("requestedTenantId", tenantId);
            debug.put("hasTenant", tenantId != null);

            return ResponseEntity.ok(ApiResponse.success(debug));
        } catch (InsufficientPermissionException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(ApiResponse.error(e.getMessage()));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(ApiResponse.error(e.getMessage()));
        } catch (Exception e) {
            log.error("Failed to inspect payment context", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(ApiResponse.error("Failed to inspect payment context"));
        }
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
            paymentContextService.validateTenantAccess(userId, tenantId);
            String reason = request.reasonPresent()
                    ? request.reason()
                    : "User requested cancellation";

            // Check if user is OWNER of the tenant
            String userEmail = userDetails.getUsername();
            if (!tenantPermissionValidator.isOwner(tenantId, userEmail)) {
                throw new InsufficientPermissionException("Only OWNER can cancel payments");
            }

            com.chatbot.core.payment.transaction.model.SimplePayment payment =
                simplePaymentService.getPaymentByReferenceAndTenant(referenceCode, tenantId);

            // Security check: user can only cancel their own payments
            if (!payment.getUserId().equals(userId)) {
                return ResponseEntity.status(HttpStatus.FORBIDDEN).body(ApiResponse.error("Request failed", "You can only cancel your own payments"));
            }

            paymentCancellationService.cancelPayment(referenceCode, reason);

            return ResponseEntity.ok(ApiResponse.success("Payment cancelled successfully"));

        } catch (InsufficientPermissionException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(ApiResponse.error(e.getMessage()));
        } catch (PaymentNotFoundException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ApiResponse.error(e.getMessage()));
        } catch (IllegalStateException e) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(ApiResponse.error(e.getMessage()));
        } catch (Exception e) {
            log.error("Failed to cancel payment {}", referenceCode, e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(ApiResponse.error("Failed to cancel payment"));
        }
    }

    /**
     * Refund payment (admin only)
     */
    @PostMapping("/admin/refund/{referenceCode}")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(
        summary = "Request payment refund (system admin)",
        description = "Queue a completed payment refund for asynchronous processing"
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
            
            return ResponseEntity.accepted()
                .body(ApiResponse.success("Refund request accepted and is pending processing"));
            
        } catch (PaymentNotFoundException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ApiResponse.error(e.getMessage()));
        } catch (IllegalStateException e) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(ApiResponse.error(e.getMessage()));
        } catch (Exception e) {
            log.error("Failed to refund payment {}", referenceCode, e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(ApiResponse.error("Failed to refund payment"));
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
            paymentContextService.validateTenantAccess(userId, tenantId);

            // Check if user is OWNER of the tenant
            String userEmail = userDetails.getUsername();
            if (!tenantPermissionValidator.isOwner(tenantId, userEmail)) {
                throw new InsufficientPermissionException("Only OWNER can retry payments");
            }

            DepositResponse response = paymentRetryService.retryPayment(referenceCode, userId, tenantId);

            return ResponseEntity.ok(ApiResponse.success(response));

        } catch (InsufficientPermissionException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(ApiResponse.error(e.getMessage()));
        } catch (PaymentNotFoundException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ApiResponse.error(e.getMessage()));
        } catch (IllegalStateException e) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(ApiResponse.error(e.getMessage()));
        } catch (Exception e) {
            log.error("Failed to retry payment {}", referenceCode, e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(ApiResponse.error("Failed to retry payment"));
        }
    }

    /**
     * Get monthly deposit usage (no monthly cap is enforced)
     */
    @GetMapping("/deposit-limits")
    @Operation(
        summary = "Get monthly deposit usage",
        description = "Return current-month completed deposit statistics; no monthly deposit cap is enforced"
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
            
        } catch (InsufficientPermissionException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(ApiResponse.error(e.getMessage()));
        } catch (Exception e) {
            log.error("❌ [DEPOSIT LIMITS] Error checking limits: {}", e.getMessage(), e);
            
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(ApiResponse.error("Failed to check deposit limits"));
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
            @AuthenticationPrincipal UserDetails userDetails,
            HttpServletRequest httpRequest) {
        log.info("📶 SSE subscription for payment: {}", referenceCode);
        if (userDetails == null) {
            return sseError(HttpStatus.UNAUTHORIZED, "Unauthorized");
        }
        try {
            Long userId = paymentContextService.extractUserId(userDetails);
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
        } catch (Exception e) {
            log.error("Failed to subscribe to payment events for reference {}", referenceCode, e);
            return sseError(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to subscribe to payment events");
        }
    }

    private ResponseEntity<ApiResponse<Void>> sseError(HttpStatus status, String message) {
        return ResponseEntity.status(status)
            .contentType(MediaType.APPLICATION_JSON)
            .body(ApiResponse.error(message));
    }

    /**
     * Simulate bank payment for testing purposes.
     */
    @PostMapping({"/test/simulate-payment", "/simulate-payment"})
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(
        summary = "Simulate bank payment",
        description = "Simulate bank transfer payment completion for testing purposes (ADMIN only)"
    )
    public ResponseEntity<ApiResponse<Map<String, Object>>> simulatePayment(
            @Valid @RequestBody PaymentSimulationRequest request) {
        if (!paymentSimulationEnabled) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(ApiResponse.error("Payment simulation is disabled"));
        }
        try {
            String referenceCode = request.referenceCode().trim();
            com.chatbot.core.payment.transaction.model.SimplePayment payment =
                simplePaymentService.getPaymentByReference(referenceCode);
            if (payment.getAmount().compareTo(request.amount()) != 0) {
                return ResponseEntity.badRequest().body(ApiResponse.error("amount does not match the deposit"));
            }

            String bankTxId = "SIM-" + UUID.randomUUID();
            if (!simplePaymentService.completePayment(referenceCode, bankTxId)) {
                return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(ApiResponse.error("Payment is no longer pending"));
            }

            PaymentStatusResponse response = simplePaymentService.checkPaymentStatus(referenceCode);
            response.withFormattedDates();

            log.info("Simulated payment completion for reference: {}", referenceCode);
            return ResponseEntity.ok(ApiResponse.success(Map.of(
                "status", "success",
                "message", "Payment simulated successfully",
                "referenceCode", referenceCode,
                "bankTransactionId", bankTxId,
                "payment", response
            )));

        } catch (PaymentNotFoundException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ApiResponse.error(e.getMessage()));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(ApiResponse.error(e.getMessage()));
        } catch (Exception e) {
            log.error("Failed to simulate payment for reference {}", request.referenceCode(), e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(ApiResponse.error("Payment simulation failed"));
        }
    }
}
