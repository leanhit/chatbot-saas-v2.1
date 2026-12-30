package com.chatbot.core.payment.plan.service;

import com.chatbot.core.payment.common.audit.PaymentAuditLog.AuditAction;
import com.chatbot.core.payment.common.audit.PaymentAuditService;
import com.chatbot.core.payment.common.event.PaymentCompletedEvent;
import com.chatbot.core.payment.plan.model.Package;
import com.chatbot.core.payment.plan.model.PackageUpgradeAudit;
import com.chatbot.core.payment.plan.model.PackageUpgradeAudit.UpgradeStatus;
import com.chatbot.core.payment.plan.port.PackageUpgradePaymentPort;
import com.chatbot.core.payment.plan.port.PackageUpgradePaymentPort.UpgradePaymentSnapshot;
import com.chatbot.core.payment.plan.repository.PackageUpgradeAuditRepository;
import com.chatbot.core.payment.plan.repository.PackageRepository;
import com.chatbot.core.tenant.service.TenantPackageService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.Objects;
import com.chatbot.shared.utils.DateUtils;

@Service
@RequiredArgsConstructor
@Slf4j
public class PaymentPackageUpgradeService {

    private final PackageUpgradeAuditRepository auditRepository;
    private final PackageRepository packageRepository;
    private final PackageService packageService;
    private final PackageUpgradePaymentPort packageUpgradePaymentPort;
    private final PaymentAuditService paymentAuditService;
    private final TenantPackageService tenantPackageService;

    /**
     * Event listener for PaymentCompletedEvent
     * This handles package upgrade in an event-driven manner
     */
    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Transactional(propagation = Propagation.REQUIRES_NEW, transactionManager = "paymentTransactionManager")
    public void handlePaymentCompletedEvent(PaymentCompletedEvent event) {
        log.info("📦 [EVENT] Handling PaymentCompletedEvent for reference: {}", event.getReferenceCode());

        if (event.getTargetPackageId() == null || event.getTargetPackageId().trim().isEmpty()) {
            log.debug("💳 Payment {} has no target package, skipping upgrade", event.getReferenceCode());
            return;
        }

        // Build snapshot from event for processing
        UpgradePaymentSnapshot payment = new UpgradePaymentSnapshot(
                event.getReferenceCode(),
                event.getUserId(),
                event.getTenantId(),
                event.getAmount(),
                event.getTargetPackageId(),
                true);

        processPackageUpgrade(payment);
    }

    /**
     * Process package upgrade after payment completion
     * This is the main business logic for package upgrade
     */
    @Transactional("paymentTransactionManager")
    public boolean processPackageUpgrade(UpgradePaymentSnapshot payment) {
        log.info("📝 [DEBUG] processPackageUpgrade called - referenceCode: {}, targetPackageId: {}, tenantId: {}",
                payment.referenceCode(), payment.targetPackageId(), payment.tenantId());

        String referenceCode = payment.referenceCode();
        UpgradePaymentSnapshot storedPayment = packageUpgradePaymentPort
                .findByReferenceCodeWithLock(referenceCode)
            .orElseThrow(() -> new IllegalStateException(
                "Cannot upgrade package for unknown payment: " + referenceCode));
        if (!storedPayment.completed()) {
            log.warn("Skipping package upgrade for payment {} not completed",
                storedPayment.referenceCode());
            return false;
        }
        if (!Objects.equals(payment.userId(), storedPayment.userId())
                || !Objects.equals(payment.tenantId(), storedPayment.tenantId())
                || payment.amount() == null
                || payment.amount().compareTo(storedPayment.amount()) != 0
                || !Objects.equals(payment.targetPackageId(), storedPayment.targetPackageId())) {
            throw new IllegalStateException(
                "Package upgrade event does not match payment " + storedPayment.referenceCode());
        }
        payment = storedPayment;

        if (payment.targetPackageId() == null || payment.targetPackageId().trim().isEmpty()) {
            log.debug("💳 Payment {} has no target package, skipping upgrade", payment.referenceCode());
            return false;
        }

        String targetPackageId = payment.targetPackageId().trim();
        var successfulAudits = auditRepository.findByPaymentReferenceCode(payment.referenceCode()).stream()
            .filter(audit -> audit.getUpgradeStatus() == UpgradeStatus.SUCCESS)
            .toList();
        if (!successfulAudits.isEmpty()) {
            boolean matchingAudit = successfulAudits.stream()
                .allMatch(audit -> Objects.equals(audit.getTenantId(), storedPayment.tenantId())
                && Objects.equals(audit.getUserId(), storedPayment.userId())
                && Objects.equals(audit.getToPackageId(), targetPackageId)
                && audit.getPaymentAmount().compareTo(storedPayment.amount()) == 0);
            if (!matchingAudit) {
                throw new IllegalStateException(
                    "Package upgrade audit does not match payment " + payment.referenceCode());
            }
            log.info("Package upgrade already applied for payment {}", payment.referenceCode());
            return true;
        }

        PackageUpgradeAudit audit = createAuditRecord(payment, targetPackageId);

        try {
            // Validate target package
            if (!isValidUpgradePackage(targetPackageId)) {
                String error = "Invalid target package " + targetPackageId;
                log.error("❌ {} for payment {}", error, payment.referenceCode());
                updateAuditAsFailed(audit, error);
                return false;
            }

            // Get target package
            Package targetPackage = packageService.getPackageByPackageId(targetPackageId)
                    .orElse(null);
            if (targetPackage == null) {
                String error = "Package " + targetPackageId + " not found";
                log.error("❌ {} for payment {}", error, payment.referenceCode());
                updateAuditAsFailed(audit, error);
                return false;
            }

            // Validate payment amount matches package price
            if (payment.amount().compareTo(targetPackage.getPrice()) != 0) {
                String error = String.format("Payment amount %s doesn't match package price %s",
                        payment.amount(), targetPackage.getPrice());
                log.error("❌ {} for payment {}", error, payment.referenceCode());
                updateAuditAsFailed(audit, error);
                return false;
            }

            // Get current package
            String currentPackageId = getCurrentPackageId(payment.tenantId());
            audit.setFromPackageId(currentPackageId);

            // Credit user balance
            packageUpgradePaymentPort.creditUserBalance(
                payment.userId(), targetPackage.getPrice(), payment.referenceCode());

            // Upgrade tenant package
            if (payment.tenantId() != null) {
                tenantPackageService.upgradeTenantPackage(payment.tenantId(), targetPackageId);
                log.info("📦 Tenant {} package successfully upgraded to: {}", payment.tenantId(), targetPackageId);
            }

            // Update audit as success
            audit.setUpgradeStatus(UpgradeStatus.SUCCESS);
            audit.setProcessedAt(DateUtils.nowUtcLocalDateTime());
            auditRepository.save(audit);

            // Log audit
            paymentAuditService.logPaymentAction(
                payment.referenceCode(),
                payment.userId(),
                payment.tenantId(),
                AuditAction.PACKAGE_UPGRADED,
                currentPackageId,
                targetPackageId,
                payment.amount(),
                "Package upgraded from " + currentPackageId + " to " + targetPackageId,
                null
            );

            log.info("✅ Package upgrade successful: {} -> {} for tenant {}",
                    currentPackageId, targetPackageId, payment.tenantId());
            return true;

        } catch (Exception e) {
            String error = "Failed to auto-upgrade: " + e.getMessage();
            log.error("❌ {} tenant {} to package {} after payment {}: {}",
                    error, payment.tenantId(), targetPackageId, payment.referenceCode(), e.getMessage(), e);
            updateAuditAsFailed(audit, error);
            return false;
        }
    }

    /**
     * Get upgrade history for tenant
     */
    @Transactional(readOnly = true, transactionManager = "sharedTransactionManager")
    public java.util.List<PackageUpgradeAudit> getUpgradeHistory(Long tenantId) {
        return auditRepository.findByTenantIdOrderByCreatedAtDesc(tenantId);
    }

    /**
     * Execute package upgrade with balance deduction
     */
    @Transactional("sharedTransactionManager")
    public boolean executeUpgradeWithBalance(Long tenantId, Long userId, String targetPackageId) {
        log.info("📦 Executing upgrade with balance for tenant: {}, package: {}", tenantId, targetPackageId);

        Package targetPackage = packageService.getPackageByPackageId(targetPackageId)
                .orElseThrow(() -> new RuntimeException("Package not found: " + targetPackageId));

        // Check if user has sufficient balance
        if (!packageUpgradePaymentPort.hasSufficientBalance(userId, targetPackage.getPrice())) {
            log.error("❌ Insufficient balance for upgrade");
            return false;
        }

        // Deduct balance
        packageUpgradePaymentPort.deductUserBalance(userId, targetPackage.getPrice());

        // Upgrade tenant package
        if (tenantId != null) {
            tenantPackageService.upgradeTenantPackage(tenantId, targetPackageId);
        }

        log.info("✅ Upgrade with balance completed");
        return true;
    }

    private PackageUpgradeAudit createAuditRecord(UpgradePaymentSnapshot payment, String targetPackageId) {
        return PackageUpgradeAudit.builder()
                .tenantId(payment.tenantId())
                .userId(payment.userId())
                .paymentReferenceCode(payment.referenceCode())
                .toPackageId(targetPackageId)
                .paymentAmount(payment.amount())
                .upgradeStatus(UpgradeStatus.PENDING)
                .build();
    }

    private void updateAuditAsFailed(PackageUpgradeAudit audit, String error) {
        audit.setUpgradeStatus(UpgradeStatus.FAILED);
        audit.setFailureReason(error);
        audit.setProcessedAt(DateUtils.nowUtcLocalDateTime());
        auditRepository.save(audit);
    }

    private boolean isValidUpgradePackage(String packageId) {
        return packageService.getPackageByPackageId(packageId)
                .map(Package::getIsActive)
                .orElse(false);
    }

    private String getCurrentPackageId(Long tenantId) {
        if (tenantId == null) return "free";
        try {
            return tenantPackageService.getCurrentTenantPackage(tenantId).getPackageId();
        } catch (Exception e) {
            log.warn("Failed to get current package ID for tenant {}: {}", tenantId, e.getMessage());
            return "free";
        }
    }
}
