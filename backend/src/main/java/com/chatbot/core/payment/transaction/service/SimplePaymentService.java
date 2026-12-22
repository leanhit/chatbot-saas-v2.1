package com.chatbot.core.payment.transaction.service;

import com.chatbot.core.payment.common.audit.PaymentAuditLog.AuditAction;
import com.chatbot.core.payment.common.audit.PaymentAuditService;
import com.chatbot.core.payment.common.event.PaymentCompletedEvent;
import com.chatbot.core.payment.common.event.PaymentFailedEvent;
import com.chatbot.core.payment.common.metrics.PaymentMetricsService;
import com.chatbot.core.payment.transaction.dto.DepositRequest;
import com.chatbot.core.payment.transaction.dto.DepositResponse;
import com.chatbot.core.payment.transaction.dto.PaymentStatusResponse;
import com.chatbot.core.payment.transaction.exception.PaymentException;
import com.chatbot.core.payment.transaction.exception.PaymentNotFoundException;
import com.chatbot.core.payment.transaction.model.PaymentStatus;
import com.chatbot.core.payment.transaction.model.SimplePayment;
import com.chatbot.core.payment.transaction.repository.SimplePaymentRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import com.chatbot.shared.utils.DateUtils;
import com.chatbot.core.payment.gateway.service.QRCodeService;
import com.chatbot.core.payment.gateway.service.BankApiService;
import com.chatbot.core.payment.plan.service.PackageValidationService;

@Service
@RequiredArgsConstructor
@Slf4j
public class SimplePaymentService {

    private final SimplePaymentRepository paymentRepository;
    private final PaymentAuditService paymentAuditService;
    private final PaymentMetricsService paymentMetricsService;
    private final ApplicationEventPublisher eventPublisher;
    private final QRCodeService qrCodeService;
    private final BankApiService bankApiService;
    private final PackageValidationService packageValidationService;
    @Value("${simplepayment.payment.min-amount:10000}")
    private BigDecimal minimumPaymentAmount = new BigDecimal("10000");
    @Value("${simplepayment.payment.max-amount:50000000}")
    private BigDecimal maximumPaymentAmount = new BigDecimal("50000000");
    @Value("${simplepayment.payment.allowed-currencies:VND}")
    private String allowedPaymentCurrencies = "VND";

    // Dependencies to be injected after gateway migration
    // private final QRCodeService qrCodeService;
    // private final BankApiService bankApiService;
    // private final RedisPaymentService redisPaymentService;
    // private final PackageUpgradeService packageUpgradeService;
    // private final UserBalanceService userBalanceService;
    private final com.chatbot.core.payment.transaction.mapper.DepositMapper depositMapper;

    /**
     * Tạo yêu cầu nạp tiền mới
     * NOTE: This is a simplified version for migration. Full implementation will be added after gateway migration.
     */
    @Transactional("paymentTransactionManager")
    public DepositResponse createDeposit(DepositRequest request, Long userId, Long tenantId) {
        if (request == null || request.amount() == null || request.amount().signum() <= 0) {
            throw new IllegalArgumentException("Deposit amount must be positive");
        }
        if (request.amount().compareTo(minimumPaymentAmount) < 0
                || request.amount().compareTo(maximumPaymentAmount) > 0) {
            throw new IllegalArgumentException(String.format(
                "Deposit amount must be between %s and %s",
                minimumPaymentAmount.toPlainString(), maximumPaymentAmount.toPlainString()));
        }
        if ("VND".equalsIgnoreCase(request.currency())
                && request.amount().stripTrailingZeros().scale() > 0) {
            throw new IllegalArgumentException("VND deposit amount must be a whole number");
        }
        boolean currencyAllowed = Arrays.stream(allowedPaymentCurrencies.split(","))
            .map(String::trim)
            .anyMatch(currency -> currency.equalsIgnoreCase(request.currency()));
        if (!currencyAllowed) {
            throw new IllegalArgumentException("Unsupported payment currency");
        }
        if (request.targetPackageId() != null) {
            if (!packageValidationService.isValidPackage(request.targetPackageId())) {
                throw new IllegalArgumentException("Target package is missing or inactive");
            }
            if (!packageValidationService.isPaymentAmountValid(
                    request.targetPackageId(), request.amount())) {
                throw new IllegalArgumentException("Deposit amount does not match the target package price");
            }
        }
        log.info("📱 Creating deposit request for user: {}, amount: {}, targetPackage: {}", 
                userId, request.amount(), request.targetPackageId());

        // Generate unique reference code
        String referenceCode = generateReferenceCode();

        // Create payment record
        SimplePayment payment = SimplePayment.builder()
                .userId(userId)
                .tenantId(tenantId)
                .amount(request.amount())
                .currency(request.currency())
                .referenceCode(referenceCode)
                .status(PaymentStatus.PENDING)
                .description(request.description())
                .targetPackageId(request.targetPackageId())
                .build();

        SimplePayment savedPayment = paymentRepository.save(payment);

        String qrContent = qrCodeService.generateQRCode(
            request.amount(), referenceCode, request.description());
        savedPayment.setQrContent(qrContent);
        savedPayment = paymentRepository.save(savedPayment);

        // Log audit
        paymentAuditService.logPaymentAction(
            referenceCode,
            userId,
            tenantId,
            AuditAction.PAYMENT_CREATED,
            null,
            "PENDING",
            request.amount(),
            "Deposit request created",
            null
        );

        // Track metrics
        paymentMetricsService.incrementPaymentCreated();
        paymentMetricsService.recordPaymentAmount(request.amount());

        log.info("✅ Deposit request created: {}", referenceCode);
        return depositMapper.toResponse(savedPayment, qrContent);
    }

    /**
     * Kiểm tra trạng thái thanh toán
     */
    @Transactional(readOnly = true, transactionManager = "paymentTransactionManager")
    public PaymentStatusResponse checkPaymentStatus(String referenceCode) {
        log.info("🔍 Checking payment status: {}", referenceCode);

        SimplePayment payment = paymentRepository.findByReferenceCode(referenceCode)
                .orElseThrow(() -> new PaymentNotFoundException("Payment not found: " + referenceCode));

        PaymentStatusResponse response = new PaymentStatusResponse();
        response.setReferenceCode(payment.getReferenceCode());
        response.setStatus(payment.getStatus().name());
        response.setAmount(payment.getAmount());
        response.setCurrency(payment.getCurrency());
        response.setDescription(payment.getDescription());
        response.setBankTransactionId(payment.getBankTransactionId());
        response.setTargetPackageId(payment.getTargetPackageId());
        response.setCreatedAt(payment.getCreatedAt());
        response.setCompletedAt(payment.getCompletedAt());
        response.setExpiresAt(payment.getExpiresAt());
        response.setUpdatedAt(payment.getUpdatedAt());
        return response;
    }

    /**
     * Get payment by reference code
     */
    @Transactional(readOnly = true, transactionManager = "paymentTransactionManager")
    public SimplePayment getPaymentByReference(String referenceCode) {
        return paymentRepository.findByReferenceCode(referenceCode)
                .orElseThrow(() -> new PaymentNotFoundException("Payment not found: " + referenceCode));
    }

    @Transactional(readOnly = true, transactionManager = "paymentTransactionManager")
    public SimplePayment getPaymentByReferenceAndTenant(String referenceCode, Long tenantId) {
        return paymentRepository.findByReferenceCodeAndTenantId(referenceCode, tenantId)
                .orElseThrow(() -> new PaymentNotFoundException("Payment not found: " + referenceCode));
    }

    /**
     * Hoàn thành thanh toán (Event-Driven version)
     * This method only updates the payment status and fires events
     * Downstream processing (package upgrade, balance credit, notifications) is handled by event listeners
     */
    @Transactional(propagation = org.springframework.transaction.annotation.Propagation.REQUIRES_NEW, transactionManager = "paymentTransactionManager")
    public boolean completePayment(String referenceCode, String bankTransactionId) {
        log.info("✅ Completing payment: {}", referenceCode);
        String normalizedBankTransactionId =
            bankTransactionId == null ? null : bankTransactionId.trim();
        if (normalizedBankTransactionId == null || normalizedBankTransactionId.isEmpty()) {
            throw new IllegalArgumentException("Bank transaction ID is required");
        }

        SimplePayment payment = paymentRepository.findByReferenceCodeWithLock(referenceCode)
                .orElseThrow(() -> new PaymentNotFoundException("Payment not found: " + referenceCode));

        if (paymentRepository.existsByBankTransactionId(normalizedBankTransactionId)
                && !normalizedBankTransactionId.equals(payment.getBankTransactionId())) {
            throw new IllegalArgumentException("Bank transaction ID is already used");
        }

        if (payment.getStatus() != PaymentStatus.PENDING) {
            log.warn("Payment {} is not pending: {}", referenceCode, payment.getStatus());
            return false;
        }

        LocalDateTime now = DateUtils.nowUtcLocalDateTime();
        if (payment.getExpiresAt() != null && !payment.getExpiresAt().isAfter(now)) {
            payment.setStatus(PaymentStatus.EXPIRED);
            paymentRepository.save(payment);
            paymentAuditService.logPaymentAction(
                referenceCode,
                payment.getUserId(),
                payment.getTenantId(),
                AuditAction.PAYMENT_EXPIRED,
                "PENDING",
                "EXPIRED",
                payment.getAmount(),
                "Payment completion rejected because the deposit expired",
                null
            );
            paymentMetricsService.incrementPaymentExpired();
            return false;
        }

        // Update payment status
        payment.setStatus(PaymentStatus.COMPLETED);
        payment.setBankTransactionId(normalizedBankTransactionId);
        payment.setCompletedAt(now);
        paymentRepository.save(payment);

        // Publish PaymentCompletedEvent for downstream processing
        eventPublisher.publishEvent(new PaymentCompletedEvent(
            this,
            referenceCode,
            payment.getUserId(),
            payment.getTenantId(),
            payment.getAmount(),
            payment.getCurrency(),
            normalizedBankTransactionId,
            payment.getTargetPackageId(),
            payment.getCompletedAt(),
            payment.getDescription()
        ));

        // Log audit
        paymentAuditService.logPaymentAction(
            referenceCode,
            payment.getUserId(),
            payment.getTenantId(),
            AuditAction.PAYMENT_COMPLETED,
            "PENDING",
            "COMPLETED",
            payment.getAmount(),
            "Payment completed successfully",
            null
        );

        // Track metrics
        paymentMetricsService.incrementPaymentCompleted();

        log.info("✅ Payment completed successfully: {}", referenceCode);
        return true;
    }

    /**
     * Lấy danh sách thanh toán của user
     */
    @Transactional(readOnly = true, transactionManager = "paymentTransactionManager")
    public List<PaymentStatusResponse> getUserPayments(Long userId, Long tenantId) {
        List<SimplePayment> payments = paymentRepository.findByUserIdAndTenantIdOrderByCreatedAtDesc(userId, tenantId);
        
        return payments.stream()
                .map(payment -> {
                    PaymentStatusResponse response = new PaymentStatusResponse();
                    response.setReferenceCode(payment.getReferenceCode());
                    response.setStatus(payment.getStatus().name());
                    response.setAmount(payment.getAmount());
                    response.setCurrency(payment.getCurrency());
                    response.setDescription(payment.getDescription());
                    response.setBankTransactionId(payment.getBankTransactionId());
                    response.setTargetPackageId(payment.getTargetPackageId());
                    response.setCreatedAt(payment.getCreatedAt());
                    response.setCompletedAt(payment.getCompletedAt());
                    response.setExpiresAt(payment.getExpiresAt());
                    response.setUpdatedAt(payment.getUpdatedAt());
                    return response;
                })
                .toList();
    }

    /**
     * Job để check các pending payments
     */
    @Transactional("paymentTransactionManager")
    public void checkPendingPayments() {
        log.info("🏦 Checking pending payments...");

        List<SimplePayment> pendingPayments = paymentRepository.findActivePendingPayments(DateUtils.nowUtcLocalDateTime());

        for (SimplePayment payment : pendingPayments) {
            try {
                var transaction = bankApiService.findCompletedTransactionByReference(
                    payment.getReferenceCode());
                if (transaction.isPresent()
                        && transaction.get().amount() != null
                        && payment.getAmount().compareTo(transaction.get().amount()) == 0) {
                    completePayment(
                        payment.getReferenceCode(),
                        transaction.get().transactionId());
                } else if (transaction.isPresent()) {
                    log.warn("Bank transaction amount mismatch for payment {}",
                        payment.getReferenceCode());
                }
            } catch (Exception e) {
                log.error("❌ Error checking payment {}: {}", payment.getReferenceCode(), e.getMessage());
            }
        }

        log.info("✅ Checked {} pending payments", pendingPayments.size());
    }

    /**
     * Get current-month deposit usage. Monthly caps are not enforced.
     */
    @Transactional(readOnly = true, transactionManager = "paymentTransactionManager")
    public Map<String, Object> getCurrentDepositLimits(Long userId, Long tenantId) {
        LocalDateTime monthStart = DateUtils.nowUtcLocalDateTime().withDayOfMonth(1)
            .withHour(0).withMinute(0).withSecond(0).withNano(0);
        Long completedCount = paymentRepository.countByTenantIdAndCreatedAtAfterAndStatus(
            tenantId, monthStart, PaymentStatus.COMPLETED);
        BigDecimal completedAmount = paymentRepository.sumAmountByTenantIdAndCreatedAtAfterAndStatus(
            tenantId, monthStart, PaymentStatus.COMPLETED);
        return Map.of(
            "userId", userId,
            "tenantId", tenantId,
            "monthStart", monthStart.toString(),
            "completedDepositsThisMonth", completedCount == null ? 0L : completedCount,
            "completedAmountThisMonth", completedAmount == null ? BigDecimal.ZERO : completedAmount,
            "monthlyLimitsEnforced", false,
            "status", "ACTIVE"
        );
    }

    private String generateReferenceCode() {
        return "PAY" + UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase();
    }
}
