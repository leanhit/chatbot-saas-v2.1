package com.chatbot.spokes.facebook.webhook.service;

import com.chatbot.spokes.facebook.connection.model.FacebookConnection;
import com.chatbot.spokes.facebook.connection.repository.FacebookConnectionRepository;
import com.chatbot.spokes.facebook.metrics.FacebookMetricsService;
import com.chatbot.spokes.facebook.webhook.dto.WebhookRequest;
import com.chatbot.spokes.facebook.webhook.dto.FacebookKafkaEvent;
import com.chatbot.spokes.facebook.webhook.model.FacebookMessageType;
import com.chatbot.spokes.facebook.webhook.processor.FacebookEventProcessor;
import lombok.extern.slf4j.Slf4j;
import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * Webhook service that receives incoming Facebook webhook payloads,
 * resolves tenant context, filters echos, and publishes individual events
 * to Kafka for asynchronous processing (or processes synchronously as fallback).
 */
@Service
@Slf4j
public class FacebookWebhookService {

    private final FacebookKafkaProducer kafkaProducer;
    private final FacebookConnectionRepository connectionRepository;
    private final FacebookEventProcessor eventProcessor;
    private final FacebookMetricsService facebookMetricsService;

    @Value("${facebook.webhook.verify-token:your_facebook_verify_token}")
    private String verifyToken;

    @Value("${facebook.app.secret:${FACEBOOK_APP_SECRET:}}")
    private String appSecret;

    @Value("${facebook.webhook.signature-check.enabled:true}")
    private boolean signatureCheckEnabled;

    @Value("${spring.profiles.active:dev}")
    private String activeProfile;

    public FacebookWebhookService(FacebookKafkaProducer kafkaProducer, 
                                  FacebookConnectionRepository connectionRepository,
                                  FacebookEventProcessor eventProcessor,
                                  FacebookMetricsService facebookMetricsService) {
        this.kafkaProducer = kafkaProducer;
        this.connectionRepository = connectionRepository;
        this.eventProcessor = eventProcessor;
        this.facebookMetricsService = facebookMetricsService;
    }

    @PostConstruct
    void reportAppSecretConfiguration() {
        facebookMetricsService.recordWebhookAppSecretConfigured(hasValidAppSecret());
    }

    /** Verify webhook request from Facebook (GET verification) */
    public boolean verifyWebhook(String mode, String challenge, String verifyToken) {
        log.info("Verifying webhook - mode: {}", mode);
        if (!"subscribe".equals(mode) || this.verifyToken == null || verifyToken == null) {
            return false;
        }
        return java.security.MessageDigest.isEqual(
                this.verifyToken.getBytes(java.nio.charset.StandardCharsets.UTF_8),
                verifyToken.getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }

    /** Verify X-Hub-Signature-256 / X-Hub-Signature HMAC-SHA256 from Facebook */
    public boolean verifySignature(String rawPayload, String signatureHeader) {
        if (!signatureCheckEnabled) {
            log.debug("Webhook signature verification disabled.");
            if (isProductionProfile()) {
                log.error("Facebook webhook signature verification cannot be disabled in production");
                return recordSignatureResult(false,
                        FacebookMetricsService.SignatureFailureReason.VERIFICATION_DISABLED_IN_PRODUCTION);
            }
            return recordSignatureResult(true);
        }

        if (!hasValidAppSecret()) {
            log.error("Facebook App Secret is missing or uses a placeholder");
            return recordSignatureResult(false, FacebookMetricsService.SignatureFailureReason.MISSING_APP_SECRET);
        }

        if (signatureHeader == null || signatureHeader.isBlank()) {
            log.warn("⚠️ Missing X-Hub-Signature / X-Hub-Signature-256 header in webhook request.");
            return recordSignatureResult(false, FacebookMetricsService.SignatureFailureReason.MISSING_SIGNATURE);
        }

        try {
            String algo = "HmacSHA256";
            String prefix = "sha256=";
            if (signatureHeader.startsWith("sha1=")) {
                algo = "HmacSHA1";
                prefix = "sha1=";
            }

            String providedHash = signatureHeader.startsWith(prefix)
                    ? signatureHeader.substring(prefix.length())
                    : signatureHeader;

            javax.crypto.Mac mac = javax.crypto.Mac.getInstance(algo);
            javax.crypto.spec.SecretKeySpec secretKeySpec = new javax.crypto.spec.SecretKeySpec(
                    appSecret.getBytes(java.nio.charset.StandardCharsets.UTF_8), algo);
            mac.init(secretKeySpec);

            byte[] calculatedHashBytes = mac.doFinal(rawPayload.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            StringBuilder hexString = new StringBuilder();
            for (byte b : calculatedHashBytes) {
                String hex = Integer.toHexString(0xff & b);
                if (hex.length() == 1) hexString.append('0');
                hexString.append(hex);
            }

            boolean isValid = java.security.MessageDigest.isEqual(
                    providedHash.toLowerCase().getBytes(java.nio.charset.StandardCharsets.UTF_8),
                    hexString.toString().toLowerCase().getBytes(java.nio.charset.StandardCharsets.UTF_8)
            );

            if (!isValid) {
                log.warn("Facebook webhook signature verification failed");
                return recordSignatureResult(false, FacebookMetricsService.SignatureFailureReason.SIGNATURE_MISMATCH);
            }
            return recordSignatureResult(true);
        } catch (Exception e) {
            log.error("❌ Error calculating webhook HMAC signature: {}", e.getMessage(), e);
            return recordSignatureResult(false, FacebookMetricsService.SignatureFailureReason.VERIFICATION_ERROR);
        }
    }

    private boolean isProductionProfile() {
        if (activeProfile == null || activeProfile.isBlank()) {
            return false;
        }
        for (String profile : activeProfile.split(",")) {
            String normalized = profile.trim();
            if ("prod".equalsIgnoreCase(normalized) || "production".equalsIgnoreCase(normalized)) {
                return true;
            }
        }
        return false;
    }

    private boolean hasValidAppSecret() {
        return appSecret != null && !appSecret.isBlank() && !appSecret.startsWith("your-");
    }

    /** Forward incoming webhook payload to Kafka for async processing or process synchronously */
    public void handleWebhookEvent(WebhookRequest request) {
        if (!"page".equals(request.getObject())) return;

        for (WebhookRequest.Entry entry : request.getEntry()) {
            if (entry.getMessaging() == null) continue;

            String pageId = entry.getId();
            Long tenantId = findTenantIdByPageId(pageId);
            if (tenantId == null) {
                log.warn("⚠️ No tenant ID found for page: {}, skipping events.", pageId);
                continue;
            }

            for (WebhookRequest.Messaging messaging : entry.getMessaging()) {
                FacebookMessageType type = classifyMessage(messaging);

                // Skip ECHO messages at producer to avoid queue flood
                if (type == FacebookMessageType.ECHO) {
                    log.info("🔄 Skipping ECHO message: " + (messaging.getMessage() != null ? messaging.getMessage().getText() : ""));
                    continue;
                }

                // Determine senderId (user PSID) and actual pageId
                String actualPageId = (messaging.getMessage() != null && Boolean.TRUE.equals(messaging.getMessage().getIsEcho()))
                        ? messaging.getSender().getId()
                        : messaging.getRecipient().getId();
                String senderId = (messaging.getMessage() != null && Boolean.TRUE.equals(messaging.getMessage().getIsEcho()))
                        ? messaging.getRecipient().getId()
                        : messaging.getSender().getId();

                FacebookKafkaEvent event = FacebookKafkaEvent.builder()
                        .tenantId(tenantId)
                        .pageId(actualPageId)
                        .senderId(senderId)
                        .messaging(messaging)
                        .build();

                if (kafkaProducer.isEnabled()) {
                    try {
                        kafkaProducer.send(senderId, event);
                        log.info("✅ [Kafka Producer] Webhook event published. Page: {}, User (Key): {}", actualPageId, senderId);
                    } catch (Exception e) {
                        facebookMetricsService.recordKafkaFallback();
                        log.warn("⚠️ [Kafka Fallback] Publish failed ({}); processing synchronously",
                                e.getClass().getSimpleName());
                        processSynchronously(event, senderId);
                    }
                } else {
                    log.info("ℹ️ [Synchronous Processing] Kafka is disabled. Processing webhook event synchronously.");
                    processSynchronously(event, senderId);
                }
            }
        }
    }

    private void processSynchronously(FacebookKafkaEvent event, String senderId) {
        try {
            eventProcessor.processEvent(event);
            log.info("✅ Synchronously processed Facebook event for user: {}", senderId);
        } catch (RuntimeException e) {
            log.error("❌ Synchronous Facebook event processing failed ({})",
                    e.getClass().getSimpleName());
            throw new IllegalStateException(
                    "Facebook event processing failed; webhook delivery must be retried", e);
        }
    }


    /**
     * Classify message type
     */
    private FacebookMessageType classifyMessage(WebhookRequest.Messaging messaging) {
        if (messaging.getMessage() != null) {
            if (Boolean.TRUE.equals(messaging.getMessage().getIsEcho())) return FacebookMessageType.ECHO;
            if (messaging.getMessage().getQuickReply() != null) return FacebookMessageType.QUICK_REPLY;
            if (messaging.getMessage().getText() != null) return FacebookMessageType.TEXT;
            if (messaging.getMessage().getAttachments() != null && !messaging.getMessage().getAttachments().isEmpty()) {
                String type = messaging.getMessage().getAttachments().get(0).getType();
                switch (type) {
                    case "image": return FacebookMessageType.IMAGE;
                    case "video": return FacebookMessageType.VIDEO;
                    case "audio": return FacebookMessageType.AUDIO;
                    case "file": return FacebookMessageType.FILE;
                    default: return FacebookMessageType.ATTACHMENT;
                }
            }
        } else if (messaging.getPostback() != null) return FacebookMessageType.POSTBACK;
        else if (messaging.getReaction() != null) return FacebookMessageType.REACTION;
        else if (messaging.getRead() != null) return FacebookMessageType.READ;
        else if (messaging.getDelivery() != null) return FacebookMessageType.DELIVERY;

        return FacebookMessageType.UNKNOWN;
    }

    /**
     * Find tenantId by querying FacebookConnection
     */
    Long findTenantIdByPageId(String pageId) {
        // 1. Try to find active and enabled connection(s)
        List<FacebookConnection> activeConnections = connectionRepository.findByPageIdForWebhook(pageId);
        if (!activeConnections.isEmpty()) {
            if (activeConnections.size() > 1) {
                long tenantCount = activeConnections.stream()
                        .map(FacebookConnection::getTenantId)
                        .filter(java.util.Objects::nonNull)
                        .distinct()
                        .count();
                if (tenantCount > 1) {
                    facebookMetricsService.recordAmbiguousPageMapping();
                    log.error("Ambiguous Facebook page mapping: pageId={} belongs to {} tenants",
                            pageId, tenantCount);
                    return null;
                }
                if (activeConnections.size() > 1) {
                    log.warn("Multiple active Facebook connections found for pageId={} in the same tenant",
                            pageId);
                }
            }
            return activeConnections.get(0).getTenantId();
        }

        return null;
    }

    private boolean recordSignatureResult(boolean accepted) {
        facebookMetricsService.recordSignatureCheck(accepted);
        return accepted;
    }

    private boolean recordSignatureResult(
            boolean accepted, FacebookMetricsService.SignatureFailureReason reason) {
        facebookMetricsService.recordSignatureCheck(accepted, reason);
        return accepted;
    }
}
