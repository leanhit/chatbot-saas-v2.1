package com.chatbot.core.webchat.service;

import com.chatbot.core.message.store.takeover.model.TakeoverMessage;
import com.chatbot.core.message.store.takeover.service.TakeoverService;
import com.chatbot.core.message.store.model.Channel;
import com.chatbot.core.message.store.model.Conversation;
import com.chatbot.core.message.store.model.Message;
import com.chatbot.core.message.store.repository.MessageRepository;
import com.chatbot.core.message.store.service.ConversationService;
import com.chatbot.core.message.store.service.MessageService;
import com.chatbot.core.penny.service.PennyBotManager;
import com.chatbot.core.kernel.tenant.TenantContext;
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
    private final WebChatRateLimiter rateLimiter;

    public void checkIpRateLimit(UUID connectionId, String clientIp) {
        rateLimiter.checkIpLimit(connectionId, clientIp);
    }

    public Optional<WebWidgetConnection> findConnectionByPublicKey(String publicKey) {
        return connectionRepository.findByPublicKeyAndIsDeletedFalse(publicKey);
    }

    /**
     * Kiểm tra Origin/Referer của request có nằm trong allowedDomains của widget không.
     * allowedDomains là chuỗi phân tách bởi dấu phẩy/chấm phẩy.
     * Danh sách rỗng = cho phép mọi origin (backward compatible).
     */
    public boolean isOriginAllowed(WebWidgetConnection connection, String origin, String referer) {
        String allowed = connection.getAllowedDomains();
        if (allowed == null || allowed.isBlank()) {
            return true;
        }
        String candidate = origin != null && !origin.isBlank() ? origin : referer;
        if (candidate == null || candidate.isBlank()) {
            // Keep compatibility with non-browser clients that do not send origin metadata.
            return true;
        }
        String host = extractHost(candidate);
        if (host == null) {
            return false;
        }
        host = host.toLowerCase();
        for (String domain : allowed.split("[,;\\s]+")) {
            String d = domain.trim().toLowerCase();
            if (d.isEmpty()) continue;
            // Hỗ trợ entry dạng *.example.com — tương đương example.com + subdomain
            if (d.startsWith("*.")) {
                d = d.substring(2);
            }
            // Cho phép exact match hoặc subdomain (api.example.com khớp example.com)
            if (host.equals(d) || host.endsWith("." + d)) {
                return true;
            }
        }
        return false;
    }

    private String extractHost(String url) {
        if (url == null || url.isBlank()) return null;
        try {
            String u = url.trim();
            if (!u.contains("://")) u = "https://" + u;
            return java.net.URI.create(u).getHost();
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * Nhận tin nhắn từ visitor, lưu DB, route sang Penny Bot nếu không bị takeover.
     */
    @Transactional(transactionManager = "messageTransactionManager", rollbackFor = Exception.class)
    public void handleVisitorMessage(WebWidgetConnection connection, WebChatMessageRequest request) {
        TenantContext.setTenantId(connection.getTenantId());
        try {
            rateLimiter.checkAndIncrement(connection.getId(), request.visitorId());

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
            rateLimiter.checkAndIncrement(connection.getId(), visitorId);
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
                    botId, text, visitorId, false);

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
