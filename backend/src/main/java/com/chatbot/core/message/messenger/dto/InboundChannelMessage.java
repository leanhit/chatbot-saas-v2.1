package com.chatbot.core.message.messenger.dto;

/**
 * Canonical inbound message đã normalize từ payload của từng kênh
 * (Facebook webhook, web widget, Zalo, Instagram...).
 * Đây là DTO nội bộ — không phải API contract.
 */
public record InboundChannelMessage(
        /** Kênh nguồn (FACEBOOK, WEB, INSTAGRAM, ZALO...) */
        com.chatbot.core.message.store.model.Channel channel,

        /** ID connection của tenant sở hữu kênh (web_widget_connections.id, facebook_connections.id...) */
        java.util.UUID connectionId,

        /** ID người dùng cuối trên platform (PSID, visitorId...) */
        String externalUserId,

        /** ID tin nhắn gốc trên platform, dùng cho idempotency/dedup */
        String externalMessageId,

        /** USER = khách nhắn, ECHO = page/business tự gửi */
        SenderType senderType,

        String content,

        /** Loại tin nhắn: TEXT, IMAGE, POSTBACK... */
        String messageType,

        /** Thời điểm gửi trên platform (epoch millis), null nếu provider không cung cấp */
        Long timestamp,

        /** Metadata riêng của provider, không đưa vào API response */
        java.util.Map<String, Object> metadata
) {
    public enum SenderType {
        USER,
        ECHO
    }
}
