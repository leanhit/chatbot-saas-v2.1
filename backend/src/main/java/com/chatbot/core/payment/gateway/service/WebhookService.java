package com.chatbot.core.payment.gateway.service;

import com.chatbot.core.payment.common.audit.PaymentAuditLog.AuditAction;
import com.chatbot.core.payment.common.audit.PaymentAuditService;
import com.chatbot.core.payment.common.event.PaymentCompletedEvent;
import com.chatbot.core.payment.common.event.PaymentFailedEvent;
import com.chatbot.core.payment.common.event.PaymentRefundedEvent;
import com.chatbot.core.payment.common.metrics.PaymentMetricsService;
import com.chatbot.core.payment.gateway.model.Webhook;
import com.chatbot.core.payment.gateway.model.Webhook.WebhookEventType;
import com.chatbot.core.payment.gateway.model.WebhookDeadLetter;
import com.chatbot.core.payment.gateway.model.WebhookDeliveryOutbox;
import com.chatbot.core.payment.gateway.repository.WebhookDeadLetterRepository;
import com.chatbot.core.payment.gateway.repository.WebhookDeliveryOutboxRepository;
import com.chatbot.core.payment.gateway.repository.WebhookRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.reactive.function.client.WebClient;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import com.chatbot.shared.utils.DateUtils;

@Service
@RequiredArgsConstructor
@Slf4j
public class WebhookService {

    private final WebhookRepository webhookRepository;
    private final WebhookDeadLetterRepository deadLetterRepository;
    private final WebhookDeliveryOutboxRepository outboxRepository;
    private final WebhookSignatureService webhookSignatureService;
    private final PaymentAuditService paymentAuditService;
    private final PaymentMetricsService paymentMetricsService;
    private final ObjectMapper objectMapper;
    private final WebClient webClient;
    @Value("${simplepayment.webhook.retry-delay:1000}")
    private long webhookRetryDelayMs = 1000;

    /** Persists webhook deliveries in the payment transaction. */
    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT)
    public void handlePaymentCompletedEvent(PaymentCompletedEvent event) {
        enqueue(WebhookEventType.PAYMENT_COMPLETED, buildPaymentPayload(event));
    }

    /** Persists webhook deliveries in the payment transaction. */
    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT)
    public void handlePaymentFailedEvent(PaymentFailedEvent event) {
        enqueue(WebhookEventType.PAYMENT_FAILED, buildPaymentFailedPayload(event));
    }

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT)
    public void handlePaymentRefundedEvent(PaymentRefundedEvent event) {
        enqueue(WebhookEventType.PAYMENT_REFUNDED, buildPaymentRefundedPayload(event));
    }

    private void enqueue(WebhookEventType eventType, Map<String, Object> payload) {
        Object reference = payload.get("referenceCode");
        if (!(reference instanceof String referenceCode) || referenceCode.isBlank()) {
            throw new IllegalArgumentException("Webhook payload requires a reference code");
        }

        List<Webhook> webhooks = webhookRepository.findActiveWebhooksForEvent(eventType);
        if (webhooks.isEmpty()) {
            return;
        }

        String payloadJson;
        try {
            payloadJson = objectMapper.writeValueAsString(payload);
        } catch (Exception e) {
            throw new IllegalStateException("Failed to serialize webhook outbox payload", e);
        }

        LocalDateTime now = DateUtils.nowUtcLocalDateTime();
        for (Webhook webhook : webhooks) {
            if (outboxRepository.existsByWebhookIdAndEventTypeAndPaymentReferenceCode(
                    webhook.getId(), eventType.name(), referenceCode)) {
                continue;
            }
            outboxRepository.save(WebhookDeliveryOutbox.builder()
                .id(UUID.randomUUID())
                .webhookId(webhook.getId())
                .webhookName(webhook.getName())
                .webhookUrl(webhook.getUrl())
                .eventType(eventType.name())
                .paymentReferenceCode(referenceCode)
                .payload(payloadJson)
                .maxAttempts(Math.max(1, webhook.getRetryCount() == null ? 1 : webhook.getRetryCount()))
                .timeoutSeconds(Math.min(60,
                    Math.max(1, webhook.getTimeoutSeconds() == null ? 10 : webhook.getTimeoutSeconds())))
                .retryDelayMs(Math.max(0, Math.min(60_000, webhookRetryDelayMs)))
                .nextAttemptAt(now)
                .status("PENDING")
                .build());
        }
    }

    @Scheduled(fixedDelayString = "${simplepayment.webhook.outbox-poll-ms:5000}")
    @SchedulerLock(name = "PaymentWebhookOutbox_dispatch", lockAtMostFor = "10m", lockAtLeastFor = "1s")
    @Transactional(transactionManager = "paymentTransactionManager")
    public void dispatchPendingWebhookDeliveries() {
        List<WebhookDeliveryOutbox> deliveries =
            outboxRepository.findTop5ByStatusAndNextAttemptAtLessThanEqualOrderByNextAttemptAtAsc(
                "PENDING", DateUtils.nowUtcLocalDateTime());

        for (WebhookDeliveryOutbox delivery : deliveries) {
            Webhook webhook = webhookRepository.findById(delivery.getWebhookId()).orElse(null);
            if (webhook == null) {
                failPermanently(delivery, "Webhook configuration no longer exists");
                continue;
            }
            if (!Boolean.TRUE.equals(webhook.getIsActive())) {
                delivery.setStatus("CANCELLED");
                delivery.setLastError("Webhook is inactive");
                delivery.setProcessedAt(DateUtils.nowUtcLocalDateTime());
                outboxRepository.save(delivery);
                continue;
            }

            try {
                String signature = webhookSignatureService.generateSignature(
                    delivery.getPayload(), webhook.getSecret());
                webClient.post()
                    .uri(webhook.getUrl())
                    .header("Content-Type", "application/json")
                    .header("X-Webhook-Signature", signature)
                    .header("X-Webhook-Event", delivery.getEventType())
                    .header("X-Webhook-Delivery-Id", delivery.getId().toString())
                    .bodyValue(delivery.getPayload())
                    .retrieve()
                    .bodyToMono(String.class)
                    .block(Duration.ofSeconds(delivery.getTimeoutSeconds()));
            } catch (Exception e) {
                String error = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
                failDelivery(delivery, webhook, error);
                continue;
            }

            delivery.setStatus("SENT");
            delivery.setProcessedAt(DateUtils.nowUtcLocalDateTime());
            delivery.setLastError(null);
            outboxRepository.save(delivery);
            webhook.recordSuccess();
            webhookRepository.save(webhook);
            paymentMetricsService.incrementWebhookSent();
            log.info("Webhook delivery {} sent to {}", delivery.getId(), delivery.getWebhookName());
            paymentAuditService.logPaymentAction(
                delivery.getPaymentReferenceCode(),
                null,
                null,
                AuditAction.WEBHOOK_SENT,
                null,
                null,
                null,
                "Webhook sent to: " + delivery.getWebhookName(),
                null);
        }
    }

    private void failDelivery(WebhookDeliveryOutbox delivery, Webhook webhook, String error) {
        int attempts = (delivery.getAttempts() == null ? 0 : delivery.getAttempts()) + 1;
        delivery.setAttempts(attempts);
        delivery.setLastError(error);
        paymentMetricsService.incrementWebhookFailed();
        log.warn("Webhook delivery {} failed on attempt {}/{}: {}",
            delivery.getId(), attempts, delivery.getMaxAttempts(), error);

        if (webhook != null) {
            webhook.setCurrentRetryAttempt(attempts - 1);
            webhook.recordFailure(error);
        }

        if (attempts >= delivery.getMaxAttempts()) {
            delivery.setStatus("FAILED");
            delivery.setProcessedAt(DateUtils.nowUtcLocalDateTime());
            delivery.setNextAttemptAt(null);
            if (webhook != null) {
                webhook.setCurrentRetryAttempt(attempts);
                webhook.setStatus("FAILED");
                webhook.setNextRetryAt(null);
            }
            saveDeadLetter(delivery, attempts, error);
        } else {
            delivery.setStatus("PENDING");
            delivery.setNextAttemptAt(DateUtils.nowUtcLocalDateTime()
                .plus(Duration.ofMillis(retryDelayForAttempt(delivery.getRetryDelayMs(), attempts))));
            if (webhook != null) {
                webhook.setStatus("ACTIVE");
                webhook.setNextRetryAt(delivery.getNextAttemptAt());
            }
        }
        outboxRepository.save(delivery);
        if (webhook != null) {
            webhookRepository.save(webhook);
        }
    }

    private void failPermanently(WebhookDeliveryOutbox delivery, String error) {
        delivery.setStatus("FAILED");
        delivery.setLastError(error);
        delivery.setProcessedAt(DateUtils.nowUtcLocalDateTime());
        delivery.setNextAttemptAt(null);
        paymentMetricsService.incrementWebhookFailed();
        log.error("Webhook delivery {} cannot be dispatched: {}", delivery.getId(), error);
        saveDeadLetter(delivery, delivery.getAttempts(), error);
        outboxRepository.save(delivery);
    }

    private void saveDeadLetter(WebhookDeliveryOutbox delivery, int attempts, String error) {
        deadLetterRepository.save(WebhookDeadLetter.builder()
            .webhookId(delivery.getWebhookId())
            .webhookName(delivery.getWebhookName())
            .webhookUrl(delivery.getWebhookUrl())
            .eventType(delivery.getEventType())
            .paymentReferenceCode(delivery.getPaymentReferenceCode())
            .retryAttempts(attempts)
            .payload(delivery.getPayload())
            .lastError(error)
            .status("PENDING")
            .build());
    }

    private long retryDelayForAttempt(Long baseDelayMs, int attempt) {
        long delayMs = Math.max(0, Math.min(60_000, baseDelayMs == null ? 1000 : baseDelayMs));
        for (int i = 1; i < attempt && delayMs < 60_000; i++) {
            delayMs = Math.min(60_000, delayMs * 2);
        }
        return delayMs;
    }

    /**
     * Build payment payload for webhook
     */
    private Map<String, Object> buildPaymentPayload(PaymentCompletedEvent event) {
        Map<String, Object> payload = new HashMap<>();
        payload.put("event", "payment.completed");
        payload.put("referenceCode", event.getReferenceCode());
        payload.put("userId", event.getUserId());
        payload.put("tenantId", event.getTenantId());
        payload.put("amount", event.getAmount());
        payload.put("currency", event.getCurrency());
        payload.put("bankTransactionId", event.getBankTransactionId());
        payload.put("targetPackageId", event.getTargetPackageId());
        payload.put("completedAt", event.getCompletedAt());
        payload.put("description", event.getDescription());
        payload.put("timestamp", DateUtils.nowUtcLocalDateTime());
        return payload;
    }

    /**
     * Build payment failed payload for webhook
     */
    private Map<String, Object> buildPaymentFailedPayload(PaymentFailedEvent event) {
        Map<String, Object> payload = new HashMap<>();
        payload.put("event", "payment.failed");
        payload.put("referenceCode", event.getReferenceCode());
        payload.put("userId", event.getUserId());
        payload.put("tenantId", event.getTenantId());
        payload.put("amount", event.getAmount());
        payload.put("currency", event.getCurrency());
        payload.put("failureReason", event.getFailureReason());
        payload.put("targetPackageId", event.getTargetPackageId());
        payload.put("failedAt", event.getFailedAt());
        payload.put("timestamp", DateUtils.nowUtcLocalDateTime());
        return payload;
    }

    private Map<String, Object> buildPaymentRefundedPayload(PaymentRefundedEvent event) {
        Map<String, Object> payload = new HashMap<>();
        payload.put("event", "payment.refunded");
        payload.put("referenceCode", event.getReferenceCode());
        payload.put("userId", event.getUserId());
        payload.put("tenantId", event.getTenantId());
        payload.put("amount", event.getAmount());
        payload.put("currency", event.getCurrency());
        payload.put("reason", event.getReason());
        payload.put("refundedAt", event.getRefundedAt());
        payload.put("timestamp", DateUtils.nowUtcLocalDateTime());
        return payload;
    }

    /**
     * Create new webhook
     */
    @Transactional(transactionManager = "paymentTransactionManager")
    public Webhook createWebhook(Webhook webhook) {
        log.info("🔔 Creating new webhook: {}", webhook.getName());

        if (webhook.getUrl() != null && webhookRepository.existsByUrl(webhook.getUrl())) {
            throw new RuntimeException("Webhook URL already exists");
        }

        return webhookRepository.save(webhook);
    }

    /**
     * Update webhook
     */
    @Transactional(transactionManager = "paymentTransactionManager")
    public Webhook updateWebhook(Long id, Webhook updatedWebhook) {
        log.info("🔔 Updating webhook ID: {}", id);

        return webhookRepository.findById(id).map(existing -> {
            if (updatedWebhook.getName() != null) existing.setName(updatedWebhook.getName());
            if (updatedWebhook.getUrl() != null) existing.setUrl(updatedWebhook.getUrl());
            if (updatedWebhook.getEventTypes() != null) existing.setEventTypes(updatedWebhook.getEventTypes());
            if (updatedWebhook.getSecret() != null) existing.setSecret(updatedWebhook.getSecret());
            if (updatedWebhook.getIsActive() != null) existing.setIsActive(updatedWebhook.getIsActive());
            return webhookRepository.save(existing);
        }).orElseGet(() -> {
            updatedWebhook.setId(id);
            return webhookRepository.save(updatedWebhook);
        });
    }

    /**
     * Get all active webhooks
     */
    @Transactional(readOnly = true, transactionManager = "paymentTransactionManager")
    public List<Webhook> getActiveWebhooks() {
        return webhookRepository.findByIsActiveTrue();
    }

    /**
     * Delete webhook by URL
     */
    @Transactional(transactionManager = "paymentTransactionManager")
    public void deleteWebhook(String url) {
        log.info("🗑️ Deleting webhook by URL: {}", url);
        webhookRepository.deleteByUrl(url);
    }

    /**
     * Delete webhook by ID
     */
    @Transactional(transactionManager = "paymentTransactionManager")
    public void deleteWebhookById(Long id) {
        log.info("🗑️ Deleting webhook by ID: {}", id);
        webhookRepository.deleteById(id);
    }
}
