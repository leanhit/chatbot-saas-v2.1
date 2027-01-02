package com.chatbot.spokes.webchat.adapter;

import com.chatbot.core.message.store.model.Channel;
import com.chatbot.core.webchat.dto.WebChatMessageRequest;
import com.chatbot.core.webchat.model.WebWidgetConnection;
import com.chatbot.core.webchat.repository.WebWidgetConnectionRepository;
import com.chatbot.core.message.messenger.ChannelAdapter;
import com.chatbot.core.message.messenger.ChannelConnectionInfo;
import com.chatbot.core.message.messenger.ChannelUserInfo;
import com.chatbot.core.message.messenger.dto.InboundChannelMessage;
import com.chatbot.core.message.messenger.dto.OutboundChannelMessage;
import com.chatbot.core.message.messenger.dto.SendChannelMessageRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Adapter kênh WEB cho web chat widget.
 * Tin nhắn đã được lưu vào bảng messages trước khi dispatch,
 * visitor nhận tin qua polling — sendMessage chỉ cần xác nhận.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class WebChannelAdapter implements ChannelAdapter {

    private final WebWidgetConnectionRepository connectionRepository;

    @Override
    public Channel getChannel() {
        return Channel.WEB;
    }

    @Override
    public boolean supportsConnection(UUID connectionId) {
        return connectionId != null && connectionRepository.existsById(connectionId);
    }

    @Override
    public InboundChannelMessage normalizeInbound(Object payload) {
        if (!(payload instanceof WebChatMessageRequest request)) {
            return null;
        }
        return new InboundChannelMessage(
                Channel.WEB,
                null, // connectionId được resolve bởi WebChatService qua publicKey
                request.visitorId(),
                request.clientMessageId(),
                InboundChannelMessage.SenderType.USER,
                request.content(),
                "TEXT",
                null,
                Map.of("visitorName", request.visitorName() == null ? "" : request.visitorName())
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
    public boolean sendMessage(UUID connectionId, String recipientExternalId, String content) {
        // Delivery qua polling: message đã persist trong DB bởi TakeoverService/MessageService
        log.debug("📤 [WebAdapter] Message for visitor {} persisted for polling (connection {})", recipientExternalId, connectionId);
        return true;
    }

    @Override
    public long countActiveConnections(Long tenantId) {
        if (tenantId == null) return 0L;
        return connectionRepository.countByTenantIdAndIsActiveTrue(tenantId);
    }

    @Override
    public String getOwnerIdForConnection(UUID connectionId) {
        return connectionRepository.findById(connectionId)
                .map(WebWidgetConnection::getOwnerId)
                .orElse(null);
    }

    @Override
    public ChannelUserInfo getUserInfo(UUID connectionId, String externalUserId) {
        // Visitor tự nhập tên trên widget (nếu có) — MVP trả về id làm tên hiển thị
        return ChannelUserInfo.builder()
                .name("Visitor " + externalUserId)
                .attributes(java.util.Map.of("visitorId", externalUserId, "channel", "WEB"))
                .build();
    }

    @Override
    public ChannelConnectionInfo getConnectionInfo(UUID connectionId) {
        return connectionRepository.findById(connectionId)
                .map(c -> new ChannelConnectionInfo(
                        Boolean.TRUE.equals(c.getIsActive())
                                ? ChannelConnectionInfo.STATUS_ACTIVE
                                : ChannelConnectionInfo.STATUS_INACTIVE,
                        c.getName()))
                .orElse(ChannelConnectionInfo.unknown());
    }

    @Override
    public Set<UUID> findConnectionIdsByStatus(Long tenantId, String status) {
        if (tenantId == null || status == null) return Set.of();
        if (ChannelConnectionInfo.STATUS_DELETED.equals(status)) {
            // Web widget dùng @Where(is_deleted=false) — entity đã xóa không query được
            return Set.of();
        }
        boolean wantActive = ChannelConnectionInfo.STATUS_ACTIVE.equals(status);
        return connectionRepository.findByTenantId(tenantId).stream()
                .filter(c -> Boolean.TRUE.equals(c.getIsActive()) == wantActive)
                .map(WebWidgetConnection::getId)
                .collect(Collectors.toSet());
    }
}
