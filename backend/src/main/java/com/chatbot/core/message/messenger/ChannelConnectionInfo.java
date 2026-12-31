package com.chatbot.core.message.messenger;

/**
 * Thông tin trạng thái của một channel connection (Facebook page, web widget, ...)
 * dùng để enrich conversation response và filter inbox.
 *
 * @param status       ACTIVE | INACTIVE | DELETED | UNKNOWN
 * @param displayName  Tên hiển thị của kênh (page name / widget name), có thể null
 */
public record ChannelConnectionInfo(String status, String displayName) {

    public static final String STATUS_ACTIVE = "ACTIVE";
    public static final String STATUS_INACTIVE = "INACTIVE";
    public static final String STATUS_DELETED = "DELETED";
    public static final String STATUS_UNKNOWN = "UNKNOWN";

    public static ChannelConnectionInfo unknown() {
        return new ChannelConnectionInfo(STATUS_UNKNOWN, null);
    }

    public boolean isDeleted() {
        return STATUS_DELETED.equals(status);
    }
}
