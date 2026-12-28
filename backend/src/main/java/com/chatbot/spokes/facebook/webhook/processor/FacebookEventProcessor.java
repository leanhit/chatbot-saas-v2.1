package com.chatbot.spokes.facebook.webhook.processor;

import com.chatbot.core.message.store.model.Conversation;
import com.chatbot.core.message.store.model.Channel;
import com.chatbot.core.message.store.model.Message;
import com.chatbot.spokes.facebook.connection.model.FacebookConnection;
import com.chatbot.spokes.facebook.connection.repository.FacebookConnectionRepository;
import com.chatbot.core.message.messenger.dto.OutboundChannelMessage;
import com.chatbot.spokes.facebook.outbound.model.FacebookOutboundMessage;
import com.chatbot.spokes.facebook.outbound.service.FacebookOutboundService;
import com.chatbot.spokes.facebook.metrics.FacebookMetricsService;
import com.chatbot.spokes.facebook.webhook.dto.WebhookRequest;
import com.chatbot.spokes.facebook.webhook.dto.FacebookKafkaEvent;
import com.chatbot.spokes.facebook.webhook.model.FacebookMessageType;
import com.chatbot.spokes.facebook.webhook.repository.FacebookInboundDedupRepository;
import com.chatbot.core.message.store.repository.MessageRepository;
import com.chatbot.core.penny.service.PennyBotManager;
import com.chatbot.core.message.store.service.ConversationService;
import com.chatbot.core.message.store.service.MessageService;
import com.chatbot.core.message.store.service.AIEscalationService;
import com.chatbot.core.message.store.service.ErrorWorkflow;
import com.chatbot.core.message.store.service.ConversationEndWorkflow;
import com.chatbot.core.message.store.takeover.service.TakeoverService;
import com.chatbot.core.message.store.takeover.model.TakeoverMessage;
import com.chatbot.core.kernel.tenant.TenantContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

/**
 * Service that processes Facebook webhook events with full business logic.
 * Independent of Kafka execution so it can be used for both Kafka consumer
 * and synchronous fallback processing.
 */
@Service("facebookEventProcessor")
@Slf4j
@RequiredArgsConstructor
public class FacebookEventProcessor {

    private final FacebookConnectionRepository connectionRepository;
    private final FacebookMetricsService facebookMetricsService;
    private final PennyBotManager pennyBotManager;
    private final FacebookOutboundService facebookOutboundService;
    private final ConversationService conversationService;
    private final MessageService messageService;
    private final TakeoverService takeoverService;
    private final AIEscalationService aiEscalationService;
    private final ErrorWorkflow errorWorkflow;
    private final ConversationEndWorkflow conversationEndWorkflow;
    private final FacebookInboundDedupRepository inboundDedupRepository;
    private final MessageRepository messageRepository;

    @Transactional(transactionManager = "spokesTransactionManager")
    public boolean tryDedup(FacebookConnection connection, String mid) {
        return claimDedup(connection, mid).isPresent();
    }

    @Transactional(transactionManager = "spokesTransactionManager")
    public void markDedupProcessed(FacebookConnection connection, String mid, UUID processingToken) {
        if (connection == null || mid == null || processingToken == null) return;
        LocalDateTime now = com.chatbot.shared.utils.DateUtils.nowUtcLocalDateTime();
        inboundDedupRepository.markProcessed(
                connection.getTenantId(), connection.getPageId(), mid, processingToken, now);
    }

    @Transactional(transactionManager = "spokesTransactionManager")
    public void markDedupFailed(
            FacebookConnection connection, String mid, UUID processingToken, String error) {
        if (connection == null || mid == null || processingToken == null) return;
        LocalDateTime now = com.chatbot.shared.utils.DateUtils.nowUtcLocalDateTime();
        String errorMessage = error != null && error.length() > 500 ? error.substring(0, 500) : error;
        inboundDedupRepository.markFailed(
                connection.getTenantId(), connection.getPageId(), mid, processingToken, errorMessage, now);
    }

    private Optional<UUID> claimDedup(FacebookConnection connection, String mid) {
        if (connection == null || mid == null || connection.getTenantId() == null
                || connection.getPageId() == null) return Optional.empty();
        UUID processingToken = UUID.randomUUID();
        LocalDateTime now = com.chatbot.shared.utils.DateUtils.nowUtcLocalDateTime();
        LocalDateTime leaseExpiresAt = now.plus(15, ChronoUnit.MINUTES);
        int claimed = inboundDedupRepository.claimForProcessing(
                UUID.randomUUID(), connection.getTenantId(), connection.getPageId(), mid,
                processingToken, leaseExpiresAt, now);
        if (claimed == 0) {
            facebookMetricsService.recordInboundDuplicate();
            return Optional.empty();
        }
        return Optional.of(processingToken);
    }

    public String extractMid(WebhookRequest.Messaging messaging) {
        if (messaging == null) return null;
        if (messaging.getMessage() != null && messaging.getMessage().getMid() != null) {
            return messaging.getMessage().getMid();
        }
        if (messaging.getPostback() != null) {
            String senderId = messaging.getSender() != null ? messaging.getSender().getId() : "unknown";
            String payload = messaging.getPostback().getPayload() != null ? messaging.getPostback().getPayload() : "";
            Long timestamp = messaging.getTimestamp();
            return "postback:" + senderId + ":" + payload + (timestamp != null ? ":" + timestamp : "");
        }
        if (messaging.getReaction() != null && messaging.getReaction().getMid() != null) {
            String senderId = messaging.getSender() != null ? messaging.getSender().getId() : "unknown";
            String action = messaging.getReaction().getAction() != null ? messaging.getReaction().getAction() : "";
            String emoji = messaging.getReaction().getEmoji() != null ? messaging.getReaction().getEmoji() : "";
            Long timestamp = messaging.getTimestamp();
            return "reaction:" + senderId + ":" + action + ":" + emoji + ":" + messaging.getReaction().getMid()
                    + (timestamp != null ? ":" + timestamp : "");
        }
        if (messaging.getReferral() != null) {
            String senderId = messaging.getSender() != null ? messaging.getSender().getId() : "unknown";
            return "referral:" + senderId + ":" + String.valueOf(messaging.getReferral().getRef());
        }
        return null;
    }

    /**
     * Process Facebook event directly
     */
    public void processEvent(FacebookKafkaEvent event) {
        if (event == null || event.messaging() == null) {
            log.warn("⚠️ Received empty or invalid event.");
            return;
        }

        // Set tenant context for thread-safety and partition routing
        TenantContext.setTenantId(event.tenantId());
        log.info("📥 Processing event. Tenant: {}, User: {}", event.tenantId(), event.senderId());
        long startedAt = System.nanoTime();
        FacebookMessageType eventType = FacebookMessageType.UNKNOWN;
        String outcome = "processed";
        FacebookConnection processingConnection = null;
        String processingMid = null;
        UUID processingToken = null;

        try {
            // Get connection with tenantId and pageId
            Optional<FacebookConnection> connectionOpt = connectionRepository.findByTenantIdAndPageId(
                    event.tenantId(), event.pageId()
            );

            if (connectionOpt.isEmpty() || !connectionOpt.get().isEnabled()) {
                log.warn("⚠️ Connection disabled or not found for Tenant: {}, Page: {}", event.tenantId(), event.pageId());
                outcome = "ignored";
                return;
            }

            FacebookConnection connection = connectionOpt.get();
            WebhookRequest.Messaging messaging = event.messaging();
            eventType = classifyMessage(messaging);
            processingConnection = connection;
            processingMid = extractMid(messaging);
            processingToken = processingMid == null ? null : claimDedup(connection, processingMid).orElse(null);
            if (processingMid != null && processingToken == null) {
                outcome = "duplicate";
                return;
            }

            switch (eventType) {
                case TEXT:
                    handleTextMessage(connection, event.senderId(), messaging.getMessage());
                    break;
                case IMAGE:
                case VIDEO:
                case AUDIO:
                case FILE:
                case ATTACHMENT:
                    handleAttachmentMessage(connection, event.senderId(), messaging);
                    break;
                case QUICK_REPLY:
                    handleQuickReply(connection, event.senderId(), messaging);
                    break;
                case POSTBACK:
                    handlePostback(connection, event.senderId(), messaging);
                    break;
                case REACTION:
                    handleReaction(connection, event.senderId(), messaging);
                    break;
                case READ:
                    handleRead(connection, event.senderId(), messaging);
                    break;
                case DELIVERY:
                    handleDelivery(connection, event.senderId(), messaging);
                    break;
                case REFERRAL:
                    handleReferral(connection, event.senderId(), messaging);
                    break;
                default:
                    log.info("⚠️ Unknown message type, skipping.");
            }
            if (processingToken != null) {
                markDedupProcessed(connection, processingMid, processingToken);
            }
        } catch (Exception e) {
            outcome = "failed";
            log.error("❌ Message processing exception: {}", e.getMessage(), e);

            if (processingMid != null && processingToken != null) {
                try {
                    markDedupFailed(processingConnection, processingMid, processingToken, e.getMessage());
                } catch (Exception markFailure) {
                    log.error("Failed to mark Facebook inbound event as failed", markFailure);
                }
            }
            throw new RuntimeException("Error processing Facebook event", e);
        } finally {
            // Guarantee TenantContext clean-up to prevent context leaking
            TenantContext.clear();
            facebookMetricsService.recordInboundProcessing(
                    eventType, outcome, System.nanoTime() - startedAt);
        }
    }

    // ========== MESSAGE HANDLERS ==========

    private void handleTextMessage(FacebookConnection connection, String senderId, WebhookRequest.Message message) {
        String mid = message.getMid();
        String text = message.getText();
        if (text == null || text.isEmpty() || mid == null) return;

        log.info("✉️ Processing TEXT: " + text);

        UUID connectionId = connection.getId();
        Channel channel = Channel.FACEBOOK;

        Optional<Conversation> existingConvOpt = conversationService.findByConnectionIdAndExternalUserId(connectionId, senderId);
        Conversation conversation = existingConvOpt.orElseGet(() -> conversationService.findOrCreate(connectionId, senderId, channel));

        Message savedMessage = null;
        try {
            savedMessage = messageService.saveMessage(
                    conversation.getId(),
                    "user",
                    text,
                    FacebookMessageType.TEXT.name(),
                    Map.of("externalMessageId", mid)
            );
            log.info("✅ Saved user text message to DB. Conversation ID: " + conversation.getId() + ", Message ID: " + savedMessage.getId());
        } catch (Exception e) {
            log.error("❌ Failed to save user text message to DB: " + e.getMessage());
            errorWorkflow.handleError(conversation.getId(), "MESSAGE_SAVE_FAILED",
                    "Failed to save user message: " + e.getMessage(), "medium");
        }

        routeToPennyBot(connection, senderId, text, "text", conversation, savedMessage);
    }

    private void handleAttachmentMessage(FacebookConnection connection, String senderId, WebhookRequest.Messaging messaging) {
        String mid = messaging.getMessage().getMid();
        if (mid == null) return;

        UUID connectionId = connection.getId();
        Channel channel = Channel.FACEBOOK;
        Conversation conversation = conversationService.findOrCreate(connectionId, senderId, channel);

        messaging.getMessage().getAttachments().forEach(attachment -> {
            String type = attachment.getType();
            String url = attachment.getPayload() != null ? attachment.getPayload().getUrl() : null;

            if (url != null) {
                log.info("🖼 ATTACHMENT: type=" + type + ", url=" + url);

                Message savedMessage = null;
                try {
                    savedMessage = messageService.saveMessage(
                            conversation.getId(),
                            "user",
                            "[" + type.toUpperCase() + "]",
                            FacebookMessageType.ATTACHMENT.name(),
                            Map.of("externalMessageId", mid, "url", url, "type", type)
                    );
                    log.info("✅ Saved attachment message to DB. Message ID: " + savedMessage.getId());
                } catch (Exception e) {
                    log.error("❌ Failed to save attachment to DB: " + e.getMessage());
                }

                String attachmentText = "[" + type.toUpperCase() + "]";
                routeToPennyBot(connection, senderId, attachmentText + " (" + url + ")", type, conversation, savedMessage);
            }
        });
    }

    private void handleQuickReply(FacebookConnection connection, String senderId, WebhookRequest.Messaging messaging) {
        String payload = messaging.getMessage().getQuickReply().getPayload();
        String text = messaging.getMessage().getText();
        String messageContent = text != null && !text.isEmpty() ? text : payload;
        String mid = messaging.getMessage().getMid();

        UUID connectionId = connection.getId();
        Channel channel = Channel.FACEBOOK;
        Conversation conversation = conversationService.findOrCreate(connectionId, senderId, channel);

        Message savedMessage = null;
        try {
            savedMessage = messageService.saveMessage(
                    conversation.getId(),
                    "user",
                    messageContent,
                    FacebookMessageType.QUICK_REPLY.name(),
                    Map.of("payload", payload, "externalMessageId", mid)
            );
            log.info("✅ Saved QuickReply to DB. Message ID: " + savedMessage.getId());
        } catch (Exception e) {
            log.error("❌ Failed to save QuickReply to DB: " + e.getMessage());
        }

        routeToPennyBot(connection, senderId, "[QuickReply] " + payload, "quick_reply", conversation, savedMessage);
    }

    private void handlePostback(FacebookConnection connection, String senderId, WebhookRequest.Messaging messaging) {
        String payload = messaging.getPostback().getPayload();
        String title = messaging.getPostback().getTitle();
        String text = title != null ? title : "[Postback]";
        Long timestamp = messaging.getTimestamp();
        String postbackDedupKey = "postback:" + senderId + ":" + payload + (timestamp != null ? ":" + timestamp : "");

        UUID connectionId = connection.getId();
        Channel channel = Channel.FACEBOOK;
        Conversation conversation = conversationService.findOrCreate(connectionId, senderId, channel);

        Message savedMessage = null;
        try {
            savedMessage = messageService.saveMessage(
                    conversation.getId(),
                    "user",
                    text,
                    FacebookMessageType.POSTBACK.name(),
                    Map.of("payload", payload, "externalMessageId", postbackDedupKey)
            );
            log.info("✅ Saved Postback to DB. Message ID: " + savedMessage.getId());
        } catch (Exception e) {
            log.error("❌ Failed to save Postback to DB: " + e.getMessage());
        }

        routeToPennyBot(connection, senderId, "[Postback] " + payload, "postback", conversation, savedMessage);
    }

    private void handleReaction(FacebookConnection connection, String senderId, WebhookRequest.Messaging messaging) {
        if (messaging.getReaction() == null || messaging.getReaction().getEmoji() == null) return;
        String action = messaging.getReaction().getAction();
        String emoji = messaging.getReaction().getEmoji();
        String mid = messaging.getReaction().getMid();

        if (mid == null) return;
        log.info("❤️ REACTION: action=" + action + ", emoji=" + emoji);
    }

    private void handleRead(FacebookConnection connection, String senderId, WebhookRequest.Messaging messaging) {
        Long watermark = messaging.getRead() != null ? messaging.getRead().getWatermark() : null;
        java.time.LocalDateTime readAt = watermark != null
                ? java.time.LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli(watermark), java.time.ZoneOffset.UTC)
                : com.chatbot.shared.utils.DateUtils.nowUtcLocalDateTime();
        conversationService.findByConnectionIdAndExternalUserId(connection.getId(), senderId)
                .ifPresent(conversation -> {
                    java.util.List<Message> messages =
                            messageRepository.findByConversationIdAndTenantId(conversation.getId(), connection.getTenantId());
                    for (Message message : messages) {
                        if (!"user".equals(message.getSender()) && message.getSentTime() != null
                                && message.getSentTime().isBefore(readAt) && message.getReadAt() == null) {
                            message.setReadAt(readAt);
                        }
                    }
                    messageRepository.saveAll(messages);
                });
    }

    private void handleDelivery(FacebookConnection connection, String senderId,
                                WebhookRequest.Messaging messaging) {
        if (messaging.getDelivery() == null || messaging.getDelivery().getMids() == null) return;
        java.time.LocalDateTime deliveredAt = messaging.getDelivery().getWatermark() != null
                ? java.time.LocalDateTime.ofInstant(
                        java.time.Instant.ofEpochMilli(messaging.getDelivery().getWatermark()),
                        java.time.ZoneOffset.UTC)
                : com.chatbot.shared.utils.DateUtils.nowUtcLocalDateTime();
        for (String mid : messaging.getDelivery().getMids()) {
            messageRepository.findByExternalMessageIdAndTenantId(mid, connection.getTenantId())
                    .ifPresent(message -> {
                        if (message.getDeliveredAt() == null) {
                            message.setDeliveredAt(deliveredAt);
                            messageRepository.save(message);
                        }
                    });
        }
    }

    private void handleReferral(FacebookConnection connection, String senderId,
                                WebhookRequest.Messaging messaging) {
        WebhookRequest.Referral referral = messaging.getReferral();
        if (referral == null) return;
        Conversation conversation = conversationService.findOrCreate(
                connection.getId(), senderId, Channel.FACEBOOK);
        String text = "[Referral] " + (referral.getRef() != null ? referral.getRef()
                : referral.getSource() != null ? referral.getSource() : "Facebook");
        try {
            messageService.saveMessage(
                    conversation.getId(),
                    "user",
                    text,
                    FacebookMessageType.REFERRAL.name(),
                    java.util.Map.of(
                            "externalMessageId", "referral:" + senderId + ":" + text,
                            "ref", referral.getRef() != null ? referral.getRef() : "",
                            "source", referral.getSource() != null ? referral.getSource() : "",
                            "adId", referral.getAdId() != null ? referral.getAdId() : "",
                            "postId", referral.getPostId() != null ? referral.getPostId() : ""));
        } catch (Exception e) {
            log.error("Failed to save Facebook referral message: {}", e.getMessage());
        }
    }

    /**
     * Route event to PennyBot if not taken over by human Agent
     */
    private void routeToPennyBot(FacebookConnection connection, String senderId, String messageText, String messageType, Conversation conversation, Message userMessage) {
        log.info("🤖 [Penny] Starting message processing...");

        try {
            // Save to Redis for Takeover history using real DB message ID
            String messageId = (userMessage != null) ? String.valueOf(userMessage.getId()) : "user_" + System.currentTimeMillis() + "_" + (int) (Math.random() * 10000);
            TakeoverMessage takeoverMessage = new TakeoverMessage(
                    messageId,
                    String.valueOf(conversation.getId()),
                    "user",
                    messageText,
                    System.currentTimeMillis()
            );
            takeoverService.saveMessage(takeoverMessage);

            // Publish via WebSocket to UI
            try {
                takeoverService.sendToConversation(takeoverMessage);
            } catch (Exception e) {
                log.error("❌ WebSocket push error for user message: {}", e.getMessage());
            }

            // Check if conversation is taken over by Agent
            boolean isTakenOver = conversation.getIsTakenOverByAgent();

            if (isTakenOver) {
                log.info("🛑 Conversation {} is taken over by Agent. Skipping Bot reply.", conversation.getId());
                return;
            }

            // Route to Penny Bot
            if (connection.getBotId() == null || connection.getBotId().trim().isEmpty()) {
                log.warn("⚠️ Connection has no botId. Skipping bot processing.");
                return;
            }

            UUID botId = UUID.fromString(connection.getBotId());
            String botReply = null;
            try {
                botReply = pennyBotManager.processMessage(botId, messageText, senderId, connection.getOwnerId(), false);
            } catch (IllegalArgumentException e) {
                log.error("❌ Bot not found for connection {}: {}. Sending fallback response.", connection.getId(), e.getMessage());
                botReply = "Sorry, the bot configuration is missing. Please contact the administrator.";
                errorWorkflow.handleError(conversation.getId(), "BOT_NOT_CONFIGURED",
                        "Bot not found for connection " + connection.getId() + ": " + e.getMessage(), "medium");
            } catch (Exception e) {
                log.error("❌ Error processing message with bot {}: {}", botId, e.getMessage(), e);
                botReply = "Sorry, I encountered an error while processing your message. Please try again.";
                errorWorkflow.handleError(conversation.getId(), "BOT_PROCESSING_FAILED",
                        "Bot processing error: " + e.getMessage(), "high");
            }

            if (botReply != null && !botReply.trim().isEmpty()) {
                log.info("✅ [Penny] Bot handled message. Sending response...");

                // Save Bot Message to DB
                Message botMessageSaved = null;
                try {
                    botMessageSaved = messageService.saveMessage(
                            conversation.getId(),
                            "bot",
                            botReply,
                            FacebookMessageType.TEXT.name(),
                            null
                    );
                    log.info("✅ Saved bot message to DB. Message ID: " + botMessageSaved.getId());
                } catch (Exception e) {
                    log.error("❌ Failed to save bot message to DB: " + e.getMessage());
                }

                // Send to Facebook
                try {
                    String operationKey = botMessageSaved != null
                            ? "facebook:bot-reply:" + botMessageSaved.getId()
                            : "facebook:bot-reply:" + UUID.randomUUID();
                    OutboundChannelMessage outboundMessage = new OutboundChannelMessage(
                            connection.getId(),
                            senderId,
                            botReply,
                            "TEXT",
                            operationKey,
                            Map.of());
                    FacebookOutboundMessage queued =
                            facebookOutboundService.enqueue(outboundMessage, operationKey);
                    FacebookOutboundMessage result =
                            queued.getStatus() == FacebookOutboundMessage.Status.PENDING
                                    ? facebookOutboundService.sendNow(queued)
                                    : queued;
                    if (result.getStatus() == FacebookOutboundMessage.Status.SENT) {
                        log.info("✅ Sent bot reply to Facebook. Conversation ID: {}",
                                conversation.getId());
                    } else {
                        log.warn("Facebook bot reply remains in status {} for conversation {}",
                                result.getStatus(), conversation.getId());
                    }
                } catch (Exception e) {
                    log.error("❌ Failed to enqueue Facebook bot reply: {}", e.getMessage(), e);
                }

                // Save bot message to Redis for Takeover history
                if (botMessageSaved != null) {
                    TakeoverMessage botTakeoverMessage = new TakeoverMessage(
                            String.valueOf(botMessageSaved.getId()),
                            String.valueOf(conversation.getId()),
                            "bot",
                            botReply,
                            System.currentTimeMillis()
                    );
                    takeoverService.saveMessage(botTakeoverMessage);

                    // Publish bot message via WebSocket
                    try {
                        takeoverService.sendToConversation(botTakeoverMessage);
                    } catch (Exception e) {
                        log.error("❌ WebSocket push error for bot message: {}", e.getMessage());
                    }
                }
            }

            // AI-based Escalation Analysis
            try {
                aiEscalationService.analyzeAndEscalateIfNeeded(conversation.getId());
            } catch (Exception e) {
                log.error("❌ AI escalation analysis failed: {}", e.getMessage());
            }
        } catch (Exception e) {
            log.error("❌ Penny processing error: {}", e.getMessage(), e);
            throw new RuntimeException("Penny processing failed", e);
        }
    }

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
        else if (messaging.getReferral() != null) return FacebookMessageType.REFERRAL;

        return FacebookMessageType.UNKNOWN;
    }
}
