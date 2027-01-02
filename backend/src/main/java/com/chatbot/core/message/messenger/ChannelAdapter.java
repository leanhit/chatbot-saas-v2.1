package com.chatbot.core.message.messenger;

import com.chatbot.core.message.store.model.Channel;
import com.chatbot.core.message.messenger.dto.InboundChannelMessage;
import com.chatbot.core.message.messenger.dto.OutboundChannelMessage;
import com.chatbot.core.message.messenger.dto.SendChannelMessageRequest;

import java.util.UUID;

/**
 * Channel Adapter: abstraction đầy đủ cho một kênh nhắn (Facebook, Web, Instagram, Zalo...).
 * Kế thừa outbound contract của {@link ChannelMessengerService} và bổ sung
 * normalize inbound/outbound về canonical DTO.
 *
 * Mỗi spoke implement adapter riêng; {@link ChannelMessengerRouter} dispatch
 * theo {@link #getChannel()} + connectionId.
 */
public interface ChannelAdapter extends ChannelMessengerService {

    /** Kênh mà adapter này phục vụ. */
    Channel getChannel();

    /** Cho biết adapter có sở hữu connection được yêu cầu hay không. */
    default boolean supportsConnection(UUID connectionId) {
        return false;
    }

    /**
     * Normalize payload thô của provider thành {@link InboundChannelMessage}.
     *
     * @param payload payload provider-specific (ví dụ FacebookKafkaEvent, WebChatMessageRequest)
     * @return canonical inbound message, hoặc null nếu payload không phải tin nhắn hợp lệ
     */
    InboundChannelMessage normalizeInbound(Object payload);

    /**
     * Normalize request gửi tin thành {@link OutboundChannelMessage}.
     */
    OutboundChannelMessage normalizeOutbound(SendChannelMessageRequest request);

    /**
     * Dispatch outbound message đã normalize qua provider.
     * Default ủy quyền cho {@link #sendMessage(UUID, String, String)}.
     */
    default boolean sendMessage(OutboundChannelMessage message) {
        if (message == null) {
            return false;
        }
        return sendMessage(message.connectionId(), message.externalUserId(), message.content());
    }
}
