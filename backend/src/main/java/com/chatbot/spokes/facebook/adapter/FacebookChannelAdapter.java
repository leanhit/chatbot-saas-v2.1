package com.chatbot.spokes.facebook.adapter;

import com.chatbot.core.message.store.model.Channel;
import com.chatbot.core.message.messenger.ChannelAdapter;
import com.chatbot.core.message.messenger.ChannelConnectionInfo;
import com.chatbot.core.message.messenger.ChannelUserInfo;
import com.chatbot.core.message.messenger.dto.InboundChannelMessage;
import com.chatbot.core.message.messenger.dto.OutboundChannelMessage;
import com.chatbot.core.message.messenger.dto.SendChannelMessageRequest;
import com.chatbot.spokes.facebook.connection.exception.ConnectionNotFoundException;
import com.chatbot.spokes.facebook.connection.model.FacebookConnection;
import com.chatbot.spokes.facebook.connection.repository.FacebookConnectionRepository;
import com.chatbot.spokes.facebook.outbound.model.FacebookOutboundMessage;
import com.chatbot.spokes.facebook.outbound.service.FacebookOutboundService;
import com.chatbot.spokes.facebook.user.dto.FacebookUserInfo;
import com.chatbot.spokes.facebook.user.service.FacebookUserService;
import com.chatbot.spokes.facebook.webhook.dto.FacebookKafkaEvent;
import com.chatbot.spokes.facebook.webhook.dto.WebhookRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class FacebookChannelAdapter implements ChannelAdapter {

    private final FacebookConnectionRepository connectionRepository;
    private final FacebookUserService facebookUserService;
    private final FacebookOutboundService facebookOutboundService;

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
                request.messageType() == null ? "TEXT" : request.messageType(),
                request.idempotencyKey(),
                request.metadata()
        );
    }

    @Override
    public boolean sendMessage(OutboundChannelMessage message) {
        if (message == null || message.connectionId() == null
                || message.externalUserId() == null || message.externalUserId().isBlank()) {
            return false;
        }

        try {
            String operationKey = message.idempotencyKey();
            if (operationKey == null || operationKey.isBlank()) {
                operationKey = "facebook:outbound:" + UUID.randomUUID();
            }
            OutboundChannelMessage normalized = new OutboundChannelMessage(
                    message.connectionId(),
                    message.externalUserId(),
                    message.content(),
                    message.messageType() == null ? "TEXT" : message.messageType(),
                    operationKey,
                    message.metadata() == null ? Map.of() : message.metadata());
            FacebookConnection connection = connectionRepository.findById(normalized.connectionId())
                    .orElseThrow(() -> new ConnectionNotFoundException(normalized.connectionId()));
            if (connection.getTenantId() == null) {
                log.warn("Facebook connection {} missing tenantId", normalized.connectionId());
                return false;
            }
            FacebookOutboundMessage queued =
                    facebookOutboundService.enqueue(normalized, operationKey);
            if (queued.getStatus() == FacebookOutboundMessage.Status.PENDING) {
                facebookOutboundService.sendNow(queued);
            }
            log.info("Facebook adapter queued/sent message for page {}, recipient {}",
                    connection.getPageId(), normalized.externalUserId());
            return true;
        } catch (Exception e) {
            log.error("❌ [FacebookAdapter] Error sending message via Facebook connection {}: {}",
                    message.connectionId(), e.getMessage(), e);
            return false;
        }
    }

    @Override
    public boolean sendMessage(UUID connectionId, String recipientExternalId, String content) {
        if (connectionId == null || recipientExternalId == null || content == null) {
            log.warn("⚠️ [FacebookAdapter] Missing parameters for message dispatch: connectionId={}, recipient={}", connectionId, recipientExternalId);
            return false;
        }

        return sendMessage(new OutboundChannelMessage(
                connectionId,
                recipientExternalId,
                content,
                "TEXT",
                "facebook:outbound:" + UUID.randomUUID(),
                Map.of()));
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

    @Override
    public ChannelConnectionInfo getConnectionInfo(UUID connectionId) {
        return connectionRepository.findById(connectionId)
                .map(this::toConnectionInfo)
                .orElse(ChannelConnectionInfo.unknown());
    }

    @Override
    public Set<UUID> findConnectionIdsByStatus(Long tenantId, String status) {
        if (tenantId == null || status == null) return Set.of();
        return connectionRepository.findAllByTenantId(tenantId).stream()
                .filter(c -> status.equals(classify(c)))
                .map(FacebookConnection::getId)
                .collect(Collectors.toSet());
    }

    private ChannelConnectionInfo toConnectionInfo(FacebookConnection connection) {
        String displayName = connection.getBotName() != null && !connection.getBotName().isBlank()
                ? connection.getBotName()
                : connection.getPageId();
        return new ChannelConnectionInfo(classify(connection), displayName);
    }

    private String classify(FacebookConnection connection) {
        if (connection.getDeletedAt() != null) {
            return ChannelConnectionInfo.STATUS_DELETED;
        }
        return connection.isActive()
                ? ChannelConnectionInfo.STATUS_ACTIVE
                : ChannelConnectionInfo.STATUS_INACTIVE;
    }
}
