package com.chatbot.core.webchat.service;

import com.chatbot.core.message.decision.model.TakeoverMessage;
import com.chatbot.core.message.decision.service.TakeoverService;
import com.chatbot.core.message.store.model.Channel;
import com.chatbot.core.message.store.model.Conversation;
import com.chatbot.core.message.store.model.Message;
import com.chatbot.core.message.store.repository.MessageRepository;
import com.chatbot.core.message.store.service.ConversationService;
import com.chatbot.core.message.store.service.MessageService;
import com.chatbot.core.penny.service.PennyBotManager;
import com.chatbot.core.tenant.infra.TenantContext;
import com.chatbot.core.webchat.dto.WebChatMessageRequest;
import com.chatbot.core.webchat.dto.WebChatMessageResponse;
import com.chatbot.core.webchat.mapper.WebChatMapper;
import com.chatbot.core.webchat.model.WebWidgetConnection;
import com.chatbot.core.webchat.repository.WebWidgetConnectionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Xử lý tin nhắn web chat widget (kênh WEB).
 * Tái sử dụng pipeline conversation/takeover/Penny Bot của message store,
 * khác Facebook ở chỗ: không webhook ngoài, visitor poll để lấy tin nhắn.
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class WebChatService {

    private final WebWidgetConnectionRepository connectionRepository;
    private final ConversationService conversationService;
    private final MessageService messageService;
    private final MessageRepository messageRepository;
    private final PennyBotManager pennyBotManager;
    private final TakeoverService takeoverService;
    private final WebChatMapper webChatMapper;

    public Optional<WebWidgetConnection> findConnectionByPublicKey(String publicKey) {
        return connectionRepository.findByPublicKey(publicKey);
    }

    /**
     * Nhận tin nhắn từ visitor, lưu DB, route sang Penny Bot nếu không bị takeover.
     */
    @Transactional(transactionManager = "messageTransactionManager", rollbackFor = Exception.class)
    public void handleVisitorMessage(WebWidgetConnection connection, WebChatMessageRequest request) {
        TenantContext.setTenantId(connection.getTenantId());
        try {
            Conversation conversation = conversationService.findOrCreate(
                    connection.getId(), request.visitorId(), Channel.WEB);

            // Idempotency: clientMessageId đã tồn tại thì bỏ qua
            if (request.clientMessageId() != null && !request.clientMessageId().isBlank()) {
                boolean exists = messageRepository
                        .findByConversationIdAndTenantId(conversation.getId(), connection.getTenantId())
                        .stream()
                        .anyMatch(m -> request.clientMessageId().equals(m.getExternalMessageId()));
                if (exists) {
                    log.info("⚠️ [WebChat] Duplicate clientMessageId={}, skipping", request.clientMessageId());
                    return;
                }
            }

            Message saved = messageService.saveMessage(
                    conversation.getId(),
                    "user",
                    request.content(),
                    "TEXT",
                    Map.of("channel", "WEB", "visitorId", request.visitorId())
            );
            if (request.clientMessageId() != null) {
                saved.setExternalMessageId(request.clientMessageId());
                messageRepository.save(saved);
            }

            // Push realtime cho agent UI qua takeover channel
            pushToAgentInbox(conversation, saved, request.content());

            if (Boolean.TRUE.equals(conversation.getIsTakenOverByAgent())) {
                log.info("🛑 [WebChat] Conversation {} taken over. Skipping bot.", conversation.getId());
                return;
            }

            routeToBot(connection, conversation, request.visitorId(), request.content());
        } finally {
            TenantContext.clear();
        }
    }

    /**
     * Lấy tin nhắn của visitor để widget polling.
     * Trả về các message có id > sinceId (incremental).
     */
    @Transactional(readOnly = true, transactionManager = "messageTransactionManager")
    public List<WebChatMessageResponse> getMessages(WebWidgetConnection connection, String visitorId, Long sinceId) {
        TenantContext.setTenantId(connection.getTenantId());
        try {
            Optional<Conversation> convOpt = conversationService
                    .findByConnectionIdAndExternalUserId(connection.getId(), visitorId);
            if (convOpt.isEmpty()) {
                return List.of();
            }
            Conversation conversation = convOpt.get();

            return messageRepository
                    .findByConversationIdAndTenantIdOrderByCreatedAtAsc(
                            conversation.getId(), connection.getTenantId())
                    .stream()
                    .filter(m -> sinceId == null || m.getId() > sinceId)
                    .map(webChatMapper::toMessageResponse)
                    .collect(Collectors.toList());
        } finally {
            TenantContext.clear();
        }
    }

    private void pushToAgentInbox(Conversation conversation, Message saved, String content) {
        try {
            TakeoverMessage takeoverMessage = new TakeoverMessage(
                    String.valueOf(saved.getId()),
                    String.valueOf(conversation.getId()),
                    "user",
                    content,
                    System.currentTimeMillis()
            );
            takeoverService.saveMessage(takeoverMessage);
            takeoverService.sendToConversation(takeoverMessage);
        } catch (Exception e) {
            log.error("❌ [WebChat] WebSocket push error: {}", e.getMessage());
        }
    }

    private void routeToBot(WebWidgetConnection connection, Conversation conversation,
                            String visitorId, String text) {
        if (connection.getBotId() == null || connection.getBotId().isBlank()) {
            log.warn("⚠️ [WebChat] Connection {} has no botId, skipping bot.", connection.getId());
            return;
        }
        try {
            UUID botId = UUID.fromString(connection.getBotId());
            String botReply = pennyBotManager.processMessage(
                    botId, text, visitorId, connection.getOwnerId(), false);

            if (botReply == null || botReply.isBlank()) return;

            Message botMessage = messageService.saveMessage(
                    conversation.getId(), "bot", botReply, "TEXT", null);

            // Push bot reply cho agent UI
            try {
                TakeoverMessage botTakeover = new TakeoverMessage(
                        String.valueOf(botMessage.getId()),
                        String.valueOf(conversation.getId()),
                        "bot",
                        botReply,
                        System.currentTimeMillis()
                );
                takeoverService.saveMessage(botTakeover);
                takeoverService.sendToConversation(botTakeover);
            } catch (Exception e) {
                log.error("❌ [WebChat] WebSocket push error for bot reply: {}", e.getMessage());
            }
        } catch (Exception e) {
            log.error("❌ [WebChat] Bot processing error: {}", e.getMessage(), e);
        }
    }
}
