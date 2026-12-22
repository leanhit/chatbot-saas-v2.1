package com.chatbot.core.payment.transaction.service;

import com.chatbot.core.payment.common.audit.PaymentAuditLog.AuditAction;
import com.chatbot.core.payment.common.audit.PaymentAuditService;
import com.chatbot.core.payment.common.event.PaymentFailedEvent;
import com.chatbot.core.payment.common.metrics.PaymentMetricsService;
import com.chatbot.core.payment.transaction.model.PaymentStatus;
import com.chatbot.core.payment.transaction.model.SimplePayment;
import com.chatbot.core.payment.transaction.repository.SimplePaymentRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import com.chatbot.shared.utils.DateUtils;

@Service
@Slf4j
public class PaymentExpirationService {

    private final SimplePaymentRepository paymentRepository;
    private final PaymentAuditService paymentAuditService;
    private final PaymentMetricsService paymentMetricsService;
    private final ApplicationEventPublisher eventPublisher;
    private final PlatformTransactionManager paymentTransactionManager;

    public PaymentExpirationService(
            SimplePaymentRepository paymentRepository,
            PaymentAuditService paymentAuditService,
            PaymentMetricsService paymentMetricsService,
            ApplicationEventPublisher eventPublisher,
            @Qualifier("paymentTransactionManager") PlatformTransactionManager paymentTransactionManager) {
        this.paymentRepository = paymentRepository;
        this.paymentAuditService = paymentAuditService;
        this.paymentMetricsService = paymentMetricsService;
        this.eventPublisher = eventPublisher;
        this.paymentTransactionManager = paymentTransactionManager;
    }

    /**
     * Scheduled job to expire pending payments
     * Runs every hour
     */
    @Scheduled(cron = "0 0 * * * ?")
    public void expirePendingPayments() {
        log.info("⏰ Checking for expired payments...");

        LocalDateTime now = DateUtils.nowUtcLocalDateTime();
        List<SimplePayment> expiredPayments = paymentRepository.findByStatusAndExpiresAtBefore(
            PaymentStatus.PENDING, now
        );
        TransactionTemplate transactionTemplate = new TransactionTemplate(paymentTransactionManager);
        transactionTemplate.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);

        for (SimplePayment payment : expiredPayments) {
            try {
                transactionTemplate.executeWithoutResult(status -> expirePayment(payment));
            } catch (Exception e) {
                log.error("❌ Failed to expire payment {}: {}", payment.getReferenceCode(), e.getMessage());
            }
        }

        log.info("✅ Expired {} payments", expiredPayments.size());
    }

    @Transactional("paymentTransactionManager")
    public void expirePayment(SimplePayment payment) {
        log.info("⏰ Expiring payment: {}", payment.getReferenceCode());
        if (payment.getStatus() != PaymentStatus.PENDING) {
            return;
        }
        LocalDateTime now = DateUtils.nowUtcLocalDateTime();
        if (payment.getExpiresAt() == null || !payment.getExpiresAt().isBefore(now)) {
            return;
        }

        int updated = paymentRepository.expirePendingPayment(
            payment.getReferenceCode(), PaymentStatus.PENDING,
            PaymentStatus.EXPIRED, now);
        if (updated != 1) {
            return;
        }
        payment.setStatus(PaymentStatus.EXPIRED);

        // Publish event
        eventPublisher.publishEvent(new PaymentFailedEvent(
            this,
            payment.getReferenceCode(),
            payment.getUserId(),
            payment.getTenantId(),
            payment.getAmount(),
            payment.getCurrency(),
            "Payment expired",
            DateUtils.nowUtcLocalDateTime(),
            payment.getTargetPackageId()
        ));

        // Log audit
        paymentAuditService.logPaymentAction(
            payment.getReferenceCode(),
            payment.getUserId(),
            payment.getTenantId(),
            AuditAction.PAYMENT_EXPIRED,
            "PENDING",
            "EXPIRED",
            payment.getAmount(),
            "Payment expired",
            null
        );

        // Track metrics
        paymentMetricsService.incrementPaymentExpired();

        log.info("✅ Payment expired: {}", payment.getReferenceCode());
    }
}
