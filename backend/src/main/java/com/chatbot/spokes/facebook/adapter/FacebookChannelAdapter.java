package com.chatbot.spokes.facebook.adapter;

import com.chatbot.core.message.store.model.Channel;
import com.chatbot.shared.messenger.ChannelAdapter;
import com.chatbot.shared.messenger.ChannelUserInfo;
import com.chatbot.shared.messenger.dto.InboundChannelMessage;
import com.chatbot.shared.messenger.dto.OutboundChannelMessage;
import com.chatbot.shared.messenger.dto.SendChannelMessageRequest;
import com.chatbot.spokes.facebook.connection.exception.ConnectionNotFoundException;
import com.chatbot.spokes.facebook.connection.model.FacebookConnection;
import com.chatbot.spokes.facebook.connection.repository.FacebookConnectionRepository;
import com.chatbot.spokes.facebook.messenger.service.FacebookMessengerService;
import com.chatbot.spokes.facebook.user.dto.FacebookUserInfo;
import com.chatbot.spokes.facebook.user.service.FacebookUserService;
import com.chatbot.spokes.facebook.webhook.dto.FacebookKafkaEvent;
import com.chatbot.spokes.facebook.webhook.dto.WebhookRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class FacebookChannelAdapter implements ChannelAdapter {

    private final FacebookConnectionRepository connectionRepository;
    private final FacebookMessengerService facebookMessengerService;
    private final FacebookUserService facebookUserService;

    @Override
    public Channel getChannel() {
        return Channel.FACEBOOK;
    }

    @Override
    public InboundChannelMessage normalizeInbound(Object payload) {
        if (!(payload instanceof FacebookKafkaEvent event) || event.messaging() == null) {
            return null;
        }
        WebhookRequest.Messaging messaging = event.messaging();
        WebhookRequest.Message message = messaging.getMessage();

        String content = null;
        String messageType = "TEXT";
        String externalMessageId = null;
        if (message != null) {
            externalMessageId = message.getMid();
            content = message.getText();
            if ((content == null || content.isBlank()) && message.getAttachments() != null
                    && !message.getAttachments().isEmpty()) {
                messageType = "ATTACHMENT";
            }
        } else if (messaging.getPostback() != null) {
            messageType = "POSTBACK";
            content = messaging.getPostback().getPayload() != null
                    ? messaging.getPostback().getPayload()
                    : messaging.getPostback().getTitle();
        } else {
            // delivery/read/reaction — không phải tin nhắn mới
            return null;
        }

        boolean isEcho = message != null && Boolean.TRUE.equals(message.getIsEcho());
        Map<String, Object> metadata = new HashMap<>();
        metadata.put("pageId", event.pageId());
        metadata.put("tenantId", event.tenantId());
        if (messaging.getTimestamp() != null) {
            metadata.put("messagingTimestamp", messaging.getTimestamp());
        }

        return new InboundChannelMessage(
                Channel.FACEBOOK,
                null, // connectionId resolve sau qua pageId -> FacebookConnection
                event.senderId(),
                externalMessageId,
                isEcho ? InboundChannelMessage.SenderType.ECHO : InboundChannelMessage.SenderType.USER,
                content,
                messageType,
                messaging.getTimestamp(),
                metadata
        );
    }

    @Override
    public OutboundChannelMessage normalizeOutbound(SendChannelMessageRequest request) {
        if (request == null) {
            return null;
        }
        return new OutboundChannelMessage(
                request.connectionId(),
                request.externalUserId(),
                request.content(),
                request.messageType() == null ? "TEXT" : request.messageType()
        );
    }

    @Override
    public boolean sendMessage(OutboundChannelMessage message) {
        if (message == null) {
            return false;
        }
        return sendMessage(message.connectionId(), message.externalUserId(), message.content());
    }

    @Override
    public boolean sendMessage(UUID connectionId, String recipientExternalId, String content) {
        if (connectionId == null || recipientExternalId == null || content == null) {
            log.warn("⚠️ [FacebookAdapter] Missing parameters for message dispatch: connectionId={}, recipient={}", connectionId, recipientExternalId);
            return false;
        }

        try {
            FacebookConnection connection = connectionRepository.findById(connectionId)
                    .orElseThrow(() -> new ConnectionNotFoundException(connectionId));

            String pageId = connection.getPageId();
            String pageAccessToken = connection.getPageAccessToken();

            log.info("🤖 [FacebookAdapter] Dispatching message via Page ID: {} to PSID: {}", pageId, recipientExternalId);
            facebookMessengerService.sendMessageToUser(pageId, recipientExternalId, content, pageAccessToken);
            log.info("📤 [FacebookAdapter] Successfully sent message to recipient: {}", recipientExternalId);
            return true;
        } catch (Exception e) {
            log.error("❌ [FacebookAdapter] Error sending message via Facebook connection {}: {}", connectionId, e.getMessage(), e);
            return false;
        }
    }

    @Override
    public long countActiveConnections(Long tenantId) {
        if (tenantId == null) return 0L;
        return connectionRepository.countByTenantIdAndIsActiveTrue(tenantId);
    }

    @Override
    public String getOwnerIdForConnection(UUID connectionId) {
        return connectionRepository.findById(connectionId)
                .map(FacebookConnection::getOwnerId)
                .orElse(null);
    }

    @Override
    public ChannelUserInfo getUserInfo(UUID connectionId, String externalUserId) {
        try {
            FacebookConnection connection = connectionRepository.findById(connectionId).orElse(null);
            if (connection == null) return null;

            FacebookUserInfo fbInfo = facebookUserService.getUserInfo(externalUserId, connection.getPageId());
            if (fbInfo == null) return null;

            Map<String, Object> attributes = new HashMap<>();
            if (fbInfo.name() != null) {
                attributes.put("name", fbInfo.name());
                String[] parts = fbInfo.name().split(" ", 2);
                if (parts.length > 0) attributes.put("firstName", parts[0]);
                if (parts.length > 1) attributes.put("lastName", parts[1]);
            }
            if (fbInfo.psid() != null) attributes.put("psid", fbInfo.psid());
            if (fbInfo.profilePic() != null) attributes.put("hasProfilePic", true);
            if (fbInfo.odooPartnerId() != null) {
                attributes.put("odooPartnerId", fbInfo.odooPartnerId());
                attributes.put("isOdooCustomer", true);
            }

            return ChannelUserInfo.builder()
                    .name(fbInfo.name())
                    .avatarUrl(fbInfo.profilePic())
                    .attributes(attributes)
                    .build();
        } catch (Exception e) {
            log.error("❌ [FacebookAdapter] Error getting user info for PSID {}: {}", externalUserId, e.getMessage());
            return null;
        }
    }
}
