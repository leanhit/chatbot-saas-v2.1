package com.chatbot.spokes.webchat.adapter;

import com.chatbot.core.webchat.model.WebWidgetConnection;
import com.chatbot.core.webchat.repository.WebWidgetConnectionRepository;
import com.chatbot.shared.messenger.ChannelMessengerService;
import com.chatbot.shared.messenger.ChannelUserInfo;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.UUID;

/**
 * Adapter kênh WEB cho web chat widget.
 * Tin nhắn đã được lưu vào bảng messages trước khi dispatch,
 * visitor nhận tin qua polling — sendMessage chỉ cần xác nhận.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class WebChannelAdapter implements ChannelMessengerService {

    private final WebWidgetConnectionRepository connectionRepository;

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
}
