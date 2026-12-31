package com.chatbot.spokes.facebook.outbound.service;

import com.chatbot.core.kernel.tenant.TenantContext;
import com.chatbot.core.message.store.model.Channel;
import com.chatbot.core.message.store.repository.MessageRepository;
import com.chatbot.core.message.messenger.dto.OutboundChannelMessage;
import com.chatbot.spokes.facebook.connection.model.FacebookConnection;
import com.chatbot.spokes.facebook.connection.repository.FacebookConnectionRepository;
import com.chatbot.spokes.facebook.handler.FacebookErrorHandler;
import com.chatbot.spokes.facebook.metrics.FacebookMetricsService;
import com.chatbot.spokes.facebook.outbound.model.FacebookOutboundMessage;
import com.chatbot.spokes.facebook.outbound.repository.FacebookOutboundMessageRepository;
import com.chatbot.spokes.facebook.token.service.FacebookTokenManager;
import com.chatbot.shared.utils.DateUtils;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientResponseException;

import java.time.Duration;
import java.time.LocalDateTime;
import java.net.URI;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class FacebookOutboundService {

    private static final int MAX_ATTEMPTS = 5;
    private static final long[] BACKOFF_MINUTES = {1, 5, 15, 60, 360};
    private static final Set<String> ALLOWED_ATTACHMENT_SCHEMES = Set.of("http", "https");
    private static final Set<String> ALLOWED_SENDER_ACTIONS =
            Set.of("typing_on", "typing_off", "mark_seen");

    private final FacebookOutboundMessageRepository outboundRepository;
    private final FacebookConnectionRepository connectionRepository;
    private final MessageRepository messageRepository;
    private final FacebookMetricsService facebookMetricsService;
    private final WebClient webClient;
    private final ObjectMapper objectMapper;
    private final FacebookMessagingWindowPolicy messagingWindowPolicy;
    private final FacebookErrorHandler facebookErrorHandler;
    private final FacebookTokenManager facebookTokenManager;
    private final FacebookOutboundClaimService outboundClaimService;

    @Value("${facebook.graph.api.url:https://graph.facebook.com}")
    private String graphApiUrl;

    // No @Transactional: mixes FacebookConnectionRepository (facebook EMF) and
    // FacebookOutboundMessageRepository (spokes EMF) on the same DataSource —
    // a spokes tx here triggers nested-transaction failure. Each repository
    // call manages its own transaction; idempotency key guards duplicates.
    public FacebookOutboundMessage enqueue(
            OutboundChannelMessage message, String idempotencyKey) {
        Long tenantId = requireTenant();
        if (message == null || message.connectionId() == null
                || message.externalUserId() == null || message.externalUserId().isBlank()) {
            throw new IllegalArgumentException("Outbound message, connection and recipient are required");
        }
        String operationKey = firstNonBlank(
                message.idempotencyKey(), idempotencyKey,
                "facebook:outbound:" + UUID.randomUUID());
        return outboundRepository.findByTenantIdAndIdempotencyKey(
                        tenantId, operationKey)
                .orElseGet(() -> {
                    Map<String, Object> payload = new HashMap<>();
                    if (message.metadata() != null) {
                        payload.putAll(message.metadata());
                    }
                    if (message.content() != null) {
                        payload.put("text", message.content());
                    }
                    String messageType = message.messageType() != null
                            ? message.messageType() : "TEXT";
                    buildGraphPayload(FacebookOutboundMessage.builder()
                            .messageType(messageType)
                            .recipientPsid(message.externalUserId())
                            .build(), payload);
                    Object tag = payload.get("messagingTag");
                    if (tag != null) {
                        messagingWindowPolicy.normalizeMessagingTagUseCase(
                                String.valueOf(tag), payload.get("messagingPurpose"));
                    }

                    String serializedPayload;
                    try {
                        serializedPayload = objectMapper.writeValueAsString(payload);
                    } catch (JsonProcessingException exception) {
                        throw new IllegalArgumentException("Invalid outbound payload", exception);
                    }
                    FacebookConnection connection = connectionRepository.findById(message.connectionId())
                                    .filter(found -> tenantId.equals(found.getTenantId()))
                                    .orElseThrow(() -> new IllegalArgumentException(
                                            "Facebook connection not found for tenant"));
                    if (connection.getDeletedAt() != null || !connection.isActive()) {
                        throw new IllegalArgumentException(
                                "Facebook connection is deleted or inactive");
                    }
                    FacebookOutboundMessage queued = outboundRepository.save(FacebookOutboundMessage.builder()
                            .id(UUID.randomUUID())
                            .tenantId(tenantId)
                            .connectionId(connection.getId())
                            .pageId(connection.getPageId())
                            .recipientPsid(message.externalUserId())
                            .idempotencyKey(operationKey)
                            .messageType(messageType)
                            .payload(serializedPayload)
                            .status(FacebookOutboundMessage.Status.PENDING)
                            .attempts(0)
                            .build());
                    facebookMetricsService.recordOutboundResult(queued.getStatus());
                    return queued;
                });
    }

    // No @Transactional: mixes facebook + spokes repositories (see enqueue).
    public FacebookOutboundMessage sendNow(FacebookOutboundMessage outbound) {
        FacebookConnection connection = connectionRepository.findById(outbound.getConnectionId())
                .orElseThrow(() -> new IllegalArgumentException("Facebook connection not found"));
        if (!tenantMatches(connection, outbound.getTenantId())) {
            throw new IllegalArgumentException("Facebook connection outside tenant");
        }
        if (connection.getDeletedAt() != null || !connection.isActive()) {
            throw new IllegalArgumentException("Facebook connection is deleted or inactive");
        }
        if (outbound.getStatus() != FacebookOutboundMessage.Status.PENDING) {
            return outbound;
        }
        LocalDateTime now = DateUtils.nowUtcLocalDateTime();
        int claimed = outboundClaimService.claimPendingMessage(outbound.getId(), now);
        if (claimed == 0) {
            return outboundRepository.findById(outbound.getId()).orElse(outbound);
        }
        outbound.setStatus(FacebookOutboundMessage.Status.PROCESSING);
        outbound.setProcessingStartedAt(now);
        int attempt = outbound.getAttempts() + 1;
        outbound.setAttempts(attempt);
        outbound.setUpdatedAt(now);
        try {
            Map<String, Object> payload = objectMapper.readValue(
                    outbound.getPayload(), new TypeReference<>() {});
            Object tag = payload.get("messagingTag");
            String messagingTag = tag == null
                    ? null
                    : messagingWindowPolicy.normalizeMessagingTagUseCase(
                            String.valueOf(tag), payload.get("messagingPurpose"));
            if (!"SENDER_ACTION".equalsIgnoreCase(outbound.getMessageType())) {
                LocalDateTime lastUserMessageAt = messageRepository.findLastUserMessageAt(
                        outbound.getTenantId(),
                        outbound.getConnectionId(),
                        outbound.getRecipientPsid(),
                        Channel.FACEBOOK);
                if (!messagingWindowPolicy.validate(lastUserMessageAt, messagingTag)) {
                    outbound.setStatus(FacebookOutboundMessage.Status.FAILED);
                    outbound.setLastError(
                            "Facebook messaging window is closed or no inbound user message exists");
                    outbound.setNextRetryAt(null);
                    outbound.setProcessingStartedAt(null);
                    return saveWithMetrics(outbound);
                }
            }
            Map<String, Object> graphPayload = buildGraphPayload(outbound, payload);
            if (!graphPayload.containsKey("sender_action")) {
                graphPayload.put("messaging_type",
                        messagingTag != null && !messagingTag.isBlank()
                                ? "MESSAGE_TAG" : "RESPONSE");
                if (messagingTag != null && !messagingTag.isBlank()) {
                    graphPayload.put("tag", messagingTag);
                }
            }
            String response = sendToGraph(connection, graphPayload);
            Map<String, Object> responseMap = objectMapper.readValue(
                    response, new TypeReference<>() {});
            Object messageId = responseMap.get("message_id");
            outbound.setProviderMessageId(messageId != null ? messageId.toString() : null);
            outbound.setStatus(FacebookOutboundMessage.Status.SENT);
            outbound.setSentAt(DateUtils.nowUtcLocalDateTime());
            outbound.setLastError(null);
            outbound.setNextRetryAt(null);
            outbound.setProcessingStartedAt(null);
            return saveWithMetrics(outbound);
        } catch (Exception e) {
            outbound.setLastError(safeError(e));
            if (attempt >= MAX_ATTEMPTS || !isRetryableGraphRejection(e)) {
                outbound.setStatus(FacebookOutboundMessage.Status.DLQ);
                outbound.setNextRetryAt(null);
                outbound.setProcessingStartedAt(null);
            } else {
                long backoff = BACKOFF_MINUTES[
                        Math.min(attempt - 1, BACKOFF_MINUTES.length - 1)];
                outbound.setStatus(FacebookOutboundMessage.Status.PENDING);
                outbound.setNextRetryAt(DateUtils.nowUtcLocalDateTime()
                        .plusMinutes(backoff));
                outbound.setProcessingStartedAt(null);
            }
            return saveWithMetrics(outbound);
        }
    }

    private Map<String, Object> buildGraphPayload(
            FacebookOutboundMessage outbound, Map<String, Object> payload) {
        Map<String, Object> message;
        String messageType = outbound.getMessageType() == null
                ? "" : outbound.getMessageType().trim().toUpperCase(Locale.ROOT);
        if ("SENDER_ACTION".equals(messageType)) {
            if (payload.get("messagingTag") != null) {
                throw new IllegalArgumentException("Sender actions cannot use messaging tags");
            }
            return new HashMap<>(Map.of(
                    "recipient", Map.of("id", outbound.getRecipientPsid()),
                    "sender_action", requireSenderAction(payload.get("senderAction"))));
        } else if ("IMAGE".equalsIgnoreCase(messageType)
                || "VIDEO".equalsIgnoreCase(messageType)
                || "AUDIO".equalsIgnoreCase(messageType)
                || "FILE".equalsIgnoreCase(messageType)) {
            String url = requireAttachmentUrl(payload.get("url"));
            message = Map.of("attachment", Map.of(
                    "type", messageType.toLowerCase(Locale.ROOT),
                    "payload", Map.of("url", url, "is_reusable", true)));
        } else if ("QUICK_REPLY".equalsIgnoreCase(messageType)) {
            message = Map.of(
                    "text", requireText(payload.get("text")),
                    "quick_replies", requireQuickReplies(payload.get("quickReplies")));
        } else if ("TEMPLATE".equalsIgnoreCase(messageType)
                || "BUTTON".equalsIgnoreCase(messageType)) {
            Object template = payload.get("template");
            if (!(template instanceof Map<?, ?>)) {
                throw new IllegalArgumentException("Template payload must be an object");
            }
            message = Map.of("attachment", Map.of(
                    "type", "template",
                    "payload", template));
        } else if ("LIST".equals(messageType) || "LIST_TEMPLATE".equals(messageType)) {
            message = buildTemplateAttachment(
                    requireTemplatePayload(payload, "list"));
        } else if ("PRODUCT".equals(messageType) || "PRODUCT_TEMPLATE".equals(messageType)) {
            message = buildTemplateAttachment(
                    requireTemplatePayload(payload, "product"));
        } else if ("TEXT".equals(messageType)) {
            String text = requireText(payload.get("text"));
            Object quickReplies = payload.get("quickReplies");
            if (quickReplies != null) {
                message = Map.of(
                        "text", text,
                        "quick_replies", requireQuickReplies(quickReplies));
            } else {
                message = Map.of("text", text);
            }
        } else {
            throw new IllegalArgumentException("Unsupported Facebook message type");
        }
        return new HashMap<>(Map.of(
                "messaging_type", "RESPONSE",
                "recipient", Map.of("id", outbound.getRecipientPsid()),
                "message", message));
    }

    private Map<String, Object> buildTemplateAttachment(Map<?, ?> template) {
        return Map.of("attachment", Map.of(
                "type", "template",
                "payload", template));
    }

    private Map<?, ?> requireTemplatePayload(
            Map<String, Object> payload, String requiredTemplateType) {
        Object value = payload.get("template");
        if (!(value instanceof Map<?, ?> template)) {
            throw new IllegalArgumentException("Template payload must be an object");
        }
        Object templateType = template.get("template_type");
        if (!requiredTemplateType.equals(templateType)) {
            throw new IllegalArgumentException(
                    "Template payload must use template_type " + requiredTemplateType);
        }
        Object elements = template.get("elements");
        if (!(elements instanceof List<?> elementList) || elementList.isEmpty()) {
            throw new IllegalArgumentException("Template elements must be a non-empty list");
        }
        int maxElements = "list".equals(requiredTemplateType) ? 4 : 10;
        if (elementList.size() > maxElements) {
            throw new IllegalArgumentException(
                    "Template elements exceed the maximum of " + maxElements);
        }
        for (Object element : elementList) {
            if (!(element instanceof Map<?, ?> elementMap)) {
                throw new IllegalArgumentException("Template elements must be objects");
            }
        }
        if ("list".equals(requiredTemplateType)) {
            Object topElementStyle = template.get("top_element_style");
            if (topElementStyle != null
                    && !Set.of("large", "compact").contains(String.valueOf(topElementStyle))) {
                throw new IllegalArgumentException("Unsupported list top_element_style");
            }
        }
        return template;
    }

    private String requireText(Object value) {
        if (!(value instanceof String text) || text.isBlank()) {
            throw new IllegalArgumentException("Text message content is required");
        }
        return text;
    }

    private List<?> requireQuickReplies(Object value) {
        if (!(value instanceof List<?> quickReplies) || quickReplies.isEmpty()) {
            throw new IllegalArgumentException("Quick replies must be a non-empty list");
        }
        return quickReplies;
    }

    private String requireSenderAction(Object value) {
        if (!(value instanceof String action)) {
            throw new IllegalArgumentException("Sender action is required");
        }
        String normalized = action.trim().toLowerCase(Locale.ROOT);
        if (!ALLOWED_SENDER_ACTIONS.contains(normalized)) {
            throw new IllegalArgumentException("Unsupported Facebook sender action");
        }
        return normalized;
    }

    private String requireAttachmentUrl(Object value) {
        if (!(value instanceof String url) || url.isBlank()) {
            throw new IllegalArgumentException("Attachment URL is required");
        }
        URI uri;
        try {
            uri = URI.create(url);
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException("Attachment URL must be an absolute HTTP URL");
        }
        if (!uri.isAbsolute() || uri.getHost() == null
                || !ALLOWED_ATTACHMENT_SCHEMES.contains(uri.getScheme().toLowerCase(Locale.ROOT))) {
            throw new IllegalArgumentException("Attachment URL must be an absolute HTTP URL");
        }
        return url;
    }

    private String sendToGraph(
            FacebookConnection connection, Map<String, Object> graphPayload) {
        String currentToken = connection.getPageAccessToken();
        try {
            return postToGraph(currentToken, graphPayload);
        } catch (WebClientResponseException exception) {
            if (!facebookErrorHandler.isTokenExpiredError(
                    exception.getResponseBodyAsString())) {
                throw exception;
            }

            String refreshedToken = facebookTokenManager.refreshToken(connection);
            if (refreshedToken == null || refreshedToken.isBlank()
                    || refreshedToken.equals(currentToken)) {
                throw exception;
            }
            connection.setPageAccessToken(refreshedToken);
            return postToGraph(refreshedToken, graphPayload);
        }
    }

    private String postToGraph(String accessToken, Map<String, Object> graphPayload) {
        return webClient.post()
                .uri(graphApiUrl + "/v18.0/me/messages")
                .header("Authorization", "Bearer " + accessToken)
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(graphPayload)
                .retrieve()
                .bodyToMono(String.class)
                .block();
    }

    public List<FacebookOutboundMessage> dueMessages(LocalDateTime now) {
        List<FacebookOutboundMessage> due = new ArrayList<>(
                outboundRepository.findTop100ByStatusAndNextRetryAtIsNullOrderByCreatedAtAsc(
                        FacebookOutboundMessage.Status.PENDING));
        due.addAll(outboundRepository
                .findTop100ByStatusAndNextRetryAtLessThanEqualOrderByNextRetryAtAsc(
                        FacebookOutboundMessage.Status.PENDING, now));
        return due;
    }

    @Transactional(transactionManager = "spokesTransactionManager")
    public int moveStaleProcessingToDlq(LocalDateTime now) {
        int moved = outboundRepository.moveStaleProcessingToDlq(
                now.minus(Duration.ofMinutes(10)), now);
        facebookMetricsService.recordOutboundResult(
                FacebookOutboundMessage.Status.DLQ, moved);
        return moved;
    }

    private boolean tenantMatches(FacebookConnection connection, Long tenantId) {
        return connection.getTenantId() != null
                && connection.getTenantId().equals(tenantId);
    }

    private boolean isRetryableGraphRejection(Exception exception) {
        return exception instanceof WebClientResponseException response
                && response.getStatusCode().value() == 429;
    }

    private FacebookOutboundMessage saveWithMetrics(FacebookOutboundMessage outbound) {
        FacebookOutboundMessage saved = outboundRepository.save(outbound);
        facebookMetricsService.recordOutboundResult(saved.getStatus());
        return saved;
    }

    private String safeError(Exception e) {
        String message = e.getMessage();
        return message != null && message.length() > 500
                ? message.substring(0, 500) : message;
    }

    private String firstNonBlank(String preferred, String fallback, String generated) {
        if (preferred != null && !preferred.isBlank()) return preferred;
        if (fallback != null && !fallback.isBlank()) return fallback;
        return generated;
    }

    private Long requireTenant() {
        Long tenantId = TenantContext.getTenantId();
        if (tenantId == null) throw new IllegalArgumentException("Tenant context not found");
        return tenantId;
    }
}
