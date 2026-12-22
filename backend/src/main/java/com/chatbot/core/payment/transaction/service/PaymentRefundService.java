package com.chatbot.core.payment.transaction.service;

import com.chatbot.core.payment.common.audit.PaymentAuditLog.AuditAction;
import com.chatbot.core.payment.common.audit.PaymentAuditService;
import com.chatbot.core.payment.common.event.PaymentRefundedEvent;
import com.chatbot.core.payment.common.metrics.PaymentMetricsService;
import com.chatbot.core.payment.transaction.model.PaymentRefundOutbox;
import com.chatbot.core.payment.transaction.model.PaymentStatus;
import com.chatbot.core.payment.transaction.model.SimplePayment;
import com.chatbot.core.payment.transaction.repository.PaymentRefundOutboxRepository;
import com.chatbot.core.payment.transaction.repository.SimplePaymentRepository;
import com.chatbot.core.payment.transaction.exception.PaymentNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import com.chatbot.core.payment.invoice.repository.InvoiceRepository;
import com.chatbot.core.payment.invoice.model.Invoice;

import com.chatbot.shared.utils.DateUtils;

import java.time.Duration;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class PaymentRefundService {

    private final SimplePaymentRepository paymentRepository;
    private final PaymentRefundOutboxRepository refundOutboxRepository;
    private final PaymentAuditService paymentAuditService;
    private final PaymentMetricsService paymentMetricsService;
    private final InvoiceRepository invoiceRepository;
    private final ApplicationEventPublisher eventPublisher;

    @Transactional("paymentTransactionManager")
    public SimplePayment refundPayment(String referenceCode, String reason, Long adminUserId) {
        log.info("💰 Queueing refund: {} by admin: {}", referenceCode, adminUserId);

        SimplePayment payment = paymentRepository.findByReferenceCodeWithLock(referenceCode)
                .orElseThrow(() -> new PaymentNotFoundException(referenceCode));

        if (payment.getStatus() == PaymentStatus.REFUND_PENDING) {
            PaymentRefundOutbox outbox = refundOutboxRepository
                .findByPaymentReferenceCode(referenceCode)
                .orElseThrow(() -> new IllegalStateException(
                    "Refund request is pending but its outbox record is missing"));
            if ("FAILED".equals(outbox.getStatus())) {
                outbox.setStatus("PENDING");
                outbox.setAttempts(0);
                outbox.setNextAttemptAt(DateUtils.nowUtcLocalDateTime());
                outbox.setLastError(null);
                outbox.setProcessedAt(null);
                refundOutboxRepository.save(outbox);
            }
            return payment;
        }

        if (payment.getStatus() != PaymentStatus.COMPLETED) {
            throw new IllegalStateException("Only completed payments can be refunded");
        }

        payment.setStatus(PaymentStatus.REFUND_PENDING);
        paymentRepository.save(payment);
        String refundReason = reason == null || reason.isBlank() ? "Admin refund" : reason;
        refundOutboxRepository.save(PaymentRefundOutbox.builder()
            .paymentReferenceCode(referenceCode)
            .userId(payment.getUserId())
            .tenantId(payment.getTenantId())
            .amount(payment.getAmount())
            .reason(refundReason)
            .requestedBy(adminUserId)
            .status("PENDING")
            .attempts(0)
            .nextAttemptAt(DateUtils.nowUtcLocalDateTime())
            .build());

        paymentAuditService.logPaymentAction(
            referenceCode,
            payment.getUserId(),
            payment.getTenantId(),
            AuditAction.PAYMENT_REFUND_REQUESTED,
            "COMPLETED",
            "REFUND_PENDING",
            payment.getAmount(),
            "Refund queued for asynchronous processing by admin: " + adminUserId
                + "; package entitlement remains unchanged pending manual review",
            null
        );
        return payment;
    }

    @Transactional(readOnly = true, transactionManager = "paymentTransactionManager")
    public List<UUID> findDueRefundIds() {
        return refundOutboxRepository
            .findTop10ByStatusAndNextAttemptAtLessThanEqualOrderByNextAttemptAtAsc(
                "PENDING", DateUtils.nowUtcLocalDateTime())
            .stream()
            .map(PaymentRefundOutbox::getId)
            .toList();
    }

    @Transactional(readOnly = true, transactionManager = "paymentTransactionManager")
    public PaymentRefundOutbox getRefundRequest(UUID id) {
        return refundOutboxRepository.findById(id)
            .orElseThrow(() -> new IllegalStateException("Refund outbox record not found: " + id));
    }

    @Transactional("paymentTransactionManager")
    public void completeRefund(UUID id) {
        PaymentRefundOutbox outbox = refundOutboxRepository.findByIdWithLock(id)
            .orElseThrow(() -> new IllegalStateException("Refund outbox record not found: " + id));
        if (!"PENDING".equals(outbox.getStatus())) {
            return;
        }

        SimplePayment payment = paymentRepository
            .findByReferenceCodeWithLock(outbox.getPaymentReferenceCode())
            .orElseThrow(() -> new PaymentNotFoundException(outbox.getPaymentReferenceCode()));
        if (payment.getStatus() == PaymentStatus.REFUNDED) {
            markRefundCompleted(outbox);
            return;
        }
        if (payment.getStatus() != PaymentStatus.REFUND_PENDING) {
            throw new IllegalStateException(
                "Cannot complete refund for payment in status " + payment.getStatus());
        }

        payment.setStatus(PaymentStatus.REFUNDED);
        paymentRepository.save(payment);
        invoiceRepository.findByPaymentReferenceAndTenantId(
            payment.getReferenceCode(), payment.getTenantId())
            .ifPresent(invoice -> {
                invoice.setStatus(Invoice.InvoiceStatus.REFUNDED);
                invoiceRepository.save(invoice);
            });

        eventPublisher.publishEvent(new PaymentRefundedEvent(
            this,
            payment.getReferenceCode(),
            payment.getUserId(),
            payment.getTenantId(),
            payment.getAmount(),
            payment.getCurrency(),
            outbox.getReason(),
            DateUtils.nowUtcLocalDateTime()
        ));

        markRefundCompleted(outbox);
        log.info("✅ Payment refund completed: {}", payment.getReferenceCode());
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void recordRefundCompletion(PaymentRefundedEvent event) {
        paymentAuditService.logPaymentAction(
            event.getReferenceCode(),
            event.getUserId(),
            event.getTenantId(),
            AuditAction.PAYMENT_REFUNDED,
            "REFUND_PENDING",
            "REFUNDED",
            event.getAmount(),
            "Payment refund completed after balance ledger update; reason: " + event.getReason()
                + "; package entitlement remains unchanged pending manual review",
            null
        );
        paymentMetricsService.incrementPaymentRefunded();
    }

    @Transactional("paymentTransactionManager")
    public void recordRefundFailure(UUID id, Exception failure) {
        PaymentRefundOutbox outbox = refundOutboxRepository.findByIdWithLock(id)
            .orElseThrow(() -> new IllegalStateException("Refund outbox record not found: " + id));
        if (!"PENDING".equals(outbox.getStatus())) {
            return;
        }

        int attempts = outbox.getAttempts() + 1;
        outbox.setAttempts(attempts);
        String error = failure.getMessage() == null
            ? failure.getClass().getSimpleName()
            : failure.getMessage();
        outbox.setLastError(error);
        if (attempts >= 10) {
            outbox.setStatus("FAILED");
            outbox.setNextAttemptAt(null);
            outbox.setProcessedAt(DateUtils.nowUtcLocalDateTime());
            log.error("Refund {} exhausted automatic retries; admin retry is required: {}",
                outbox.getPaymentReferenceCode(), error, failure);
        } else {
            long delaySeconds = Math.min(300, 1L << Math.min(attempts - 1, 8));
            outbox.setNextAttemptAt(DateUtils.nowUtcLocalDateTime().plus(Duration.ofSeconds(delaySeconds)));
            log.warn("Refund {} failed on attempt {}/10; retrying in {} seconds: {}",
                outbox.getPaymentReferenceCode(), attempts, delaySeconds, error);
        }
        refundOutboxRepository.save(outbox);
    }

    private void markRefundCompleted(PaymentRefundOutbox outbox) {
        outbox.setStatus("COMPLETED");
        outbox.setLastError(null);
        outbox.setNextAttemptAt(null);
        outbox.setProcessedAt(DateUtils.nowUtcLocalDateTime());
        refundOutboxRepository.save(outbox);
    }
}
