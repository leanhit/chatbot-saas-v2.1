package com.chatbot.core.payment.invoice.service;

import com.chatbot.core.payment.common.audit.PaymentAuditLog.AuditAction;
import com.chatbot.core.payment.common.audit.PaymentAuditService;
import com.chatbot.core.payment.common.event.PaymentCompletedEvent;
import com.chatbot.core.payment.invoice.model.Invoice;
import com.chatbot.core.payment.invoice.model.Invoice.InvoiceStatus;
import com.chatbot.core.payment.invoice.repository.InvoiceRepository;
import com.chatbot.core.payment.transaction.repository.SimplePaymentRepository;
import com.chatbot.core.payment.transaction.model.PaymentStatus;
import com.chatbot.core.payment.plan.service.PackageService;
import com.chatbot.core.payment.plan.model.Package;
import com.chatbot.core.user.repository.UserRepository;
import com.chatbot.core.user.repository.UserProfileRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import com.chatbot.shared.utils.DateUtils;

@Service
@RequiredArgsConstructor
@Slf4j
public class InvoiceService {

    private final InvoiceRepository invoiceRepository;
    private final PaymentAuditService paymentAuditService;
    private final SimplePaymentRepository paymentRepository;
    private final UserRepository userRepository;
    private final UserProfileRepository userProfileRepository;
    private final PackageService packageService;

    /**
     * Event listener for PaymentCompletedEvent
     * Automatically generates invoice after payment completion
     */
    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Transactional(propagation = Propagation.REQUIRES_NEW, transactionManager = "paymentTransactionManager")
    public void handlePaymentCompletedEvent(PaymentCompletedEvent event) {
        log.info("📄 [EVENT] Generating invoice for payment: {}", event.getReferenceCode());

        try {
            Invoice invoice = generateInvoice(
                event.getReferenceCode(),
                event.getUserId(),
                event.getTenantId(),
                event.getAmount(),
                event.getCurrency(),
                event.getTargetPackageId(),
                event.getCompletedAt()
            );

            log.info("✅ Invoice generated: {}", invoice.getInvoiceNumber());

            // Log audit
            paymentAuditService.logPaymentAction(
                event.getReferenceCode(),
                event.getUserId(),
                event.getTenantId(),
                AuditAction.INVOICE_GENERATED,
                null,
                null,
                event.getAmount(),
                "Invoice generated: " + invoice.getInvoiceNumber(),
                null
            );

        } catch (Exception e) {
            log.error("❌ Failed to generate invoice for payment: {}", event.getReferenceCode(), e);
        }
    }

    /**
     * Generate invoice for payment
     */
    @Transactional(transactionManager = "paymentTransactionManager")
    public Invoice generateInvoice(String referenceCode, Long userId, Long tenantId,
                                   BigDecimal amount, String currency, String packageId,
                                   LocalDateTime paymentDate) {
        log.info("📄 Generating invoice for reference: {}", referenceCode);

        var payment = paymentRepository.findByReferenceCodeWithLock(referenceCode)
            .orElseThrow(() -> new IllegalStateException(
                "Cannot generate invoice for unknown payment: " + referenceCode));
        if (payment.getStatus() != PaymentStatus.COMPLETED
                && payment.getStatus() != PaymentStatus.REFUNDED) {
            throw new IllegalStateException("Cannot invoice payment in status " + payment.getStatus());
        }
        if (!payment.getUserId().equals(userId)
                || !payment.getTenantId().equals(tenantId)
                || payment.getAmount().compareTo(amount) != 0) {
            throw new IllegalStateException("Invoice details do not match the payment");
        }
        if (invoiceRepository.existsByPaymentReferenceAndTenantId(referenceCode, tenantId)) {
            return invoiceRepository.findByPaymentReferenceAndTenantId(referenceCode, tenantId)
                    .orElseThrow(() -> new IllegalStateException("Invoice idempotency lookup failed"));
        }
        var user = userRepository.findById(userId)
            .orElseThrow(() -> new IllegalStateException("Cannot invoice unknown user: " + userId));
        String userEmail = user.getEmail();
        String userName = userProfileRepository.findByUserId(userId)
            .map(profile -> profile.getFullName())
            .filter(name -> name != null && !name.isBlank())
            .orElse(userEmail);
        String packageName = packageId == null
            ? "Balance Credit"
            : packageService.getPackageByPackageId(packageId)
                .map(Package::getName)
                .orElse(packageId);
        LocalDateTime paidAt = paymentDate == null ? DateUtils.nowUtcLocalDateTime() : paymentDate;

        // Generate invoice number
        String invoiceNumber = generateInvoiceNumber();

        Invoice invoice = Invoice.builder()
                .invoiceNumber(invoiceNumber)
                .paymentId(payment.getId())
                .userId(userId)
                .tenantId(tenantId)
                .userEmail(userEmail)
                .userName(userName)
                .subtotal(amount)
                .discountAmount(BigDecimal.ZERO)
                .taxAmount(BigDecimal.ZERO)
                .totalAmount(amount)
                .currency(currency)
                .packageId(packageId)
                .packageName(packageName)
                .status(payment.getStatus() == PaymentStatus.REFUNDED
                    ? InvoiceStatus.REFUNDED
                    : InvoiceStatus.PAID)
                .paymentMethod("BANK_TRANSFER")
                .paymentReference(referenceCode)
                .paidAt(paidAt)
                .dueDate(paidAt.plusDays(30))
                .build();

        return invoiceRepository.save(invoice);
    }

    /**
     * Get invoice by invoice number (internal/admin use — not tenant-scoped)
     */
    @Transactional(readOnly = true, transactionManager = "paymentTransactionManager")
    public Invoice getInvoiceByNumber(String invoiceNumber) {
        return invoiceRepository.findByInvoiceNumber(invoiceNumber)
                .orElseThrow(() -> new RuntimeException("Invoice not found: " + invoiceNumber));
    }

    /**
     * Get invoice by invoice number scoped to tenant
     */
    @Transactional(readOnly = true, transactionManager = "paymentTransactionManager")
    public Invoice getInvoiceByNumberAndTenant(String invoiceNumber, Long tenantId) {
        if (tenantId == null) {
            throw new RuntimeException("Tenant context required");
        }
        return invoiceRepository.findByInvoiceNumberAndTenantId(invoiceNumber, tenantId)
                .orElseThrow(() -> new RuntimeException("Invoice not found: " + invoiceNumber));
    }

    /**
     * Get invoices for user (internal/admin use — not tenant-scoped)
     */
    @Transactional(readOnly = true, transactionManager = "paymentTransactionManager")
    public java.util.List<Invoice> getUserInvoices(Long userId) {
        return invoiceRepository.findByUserIdOrderByCreatedAtDesc(userId);
    }

    /**
     * Get invoices for user scoped to tenant
     */
    @Transactional(readOnly = true, transactionManager = "paymentTransactionManager")
    public java.util.List<Invoice> getUserInvoices(Long userId, Long tenantId) {
        if (tenantId == null) {
            throw new RuntimeException("Tenant context required");
        }
        return invoiceRepository.findByUserIdAndTenantIdOrderByCreatedAtDesc(userId, tenantId);
    }

    /**
     * Get invoices for tenant
     */
    @Transactional(readOnly = true, transactionManager = "paymentTransactionManager")
    public java.util.List<Invoice> getTenantInvoices(Long tenantId) {
        return invoiceRepository.findByTenantIdOrderByCreatedAtDesc(tenantId);
    }

    /**
     * Generate invoice number
     * Format: INV-YYYYMMDD-XXXXX
     */
    private String generateInvoiceNumber() {
        String datePrefix = DateUtils.nowUtcLocalDateTime().format(DateTimeFormatter.ofPattern("yyyyMMdd"));
        String suffix = com.chatbot.shared.utils.EncryptionUtils.generateSecureToken()
                .replace("-", "")
                .substring(0, 10)
                .toUpperCase(java.util.Locale.ROOT);
        return "INV-" + datePrefix + "-" + suffix;
    }

    /**
     * Update invoice status
     */
    @Transactional(transactionManager = "paymentTransactionManager")
    public Invoice updateInvoiceStatus(String invoiceNumber, InvoiceStatus status) {
        log.info("📄 Updating invoice status: {} -> {}", invoiceNumber, status);

        Invoice invoice = getInvoiceByNumber(invoiceNumber);
        invoice.setStatus(status);
        
        if (status == InvoiceStatus.PAID) {
            invoice.setPaidAt(DateUtils.nowUtcLocalDateTime());
        }

        return invoiceRepository.save(invoice);
    }

    @Transactional(transactionManager = "paymentTransactionManager")
    public Invoice updateInvoiceStatus(String invoiceNumber, Long tenantId, InvoiceStatus status) {
        if (tenantId == null) {
            throw new RuntimeException("Tenant context required");
        }
        Invoice invoice = getInvoiceByNumberAndTenant(invoiceNumber, tenantId);
        invoice.setStatus(status);
        if (status == InvoiceStatus.PAID) {
            invoice.setPaidAt(DateUtils.nowUtcLocalDateTime());
        }
        return invoiceRepository.save(invoice);
    }

    /**
     * Delete invoice (internal/admin use — not tenant-scoped)
     */
    @Transactional(transactionManager = "paymentTransactionManager")
    public void deleteInvoice(String invoiceNumber) {
        log.info("🗑️ Deleting invoice: {}", invoiceNumber);
        invoiceRepository.deleteByInvoiceNumber(invoiceNumber);
    }

    /**
     * Delete invoice scoped to tenant
     */
    @Transactional(transactionManager = "paymentTransactionManager")
    public void deleteInvoice(String invoiceNumber, Long tenantId) {
        log.info("🗑️ Deleting invoice: {} for tenant: {}", invoiceNumber, tenantId);
        if (tenantId == null) {
            throw new RuntimeException("Tenant context required");
        }
        invoiceRepository.deleteByInvoiceNumberAndTenantId(invoiceNumber, tenantId);
    }
}
