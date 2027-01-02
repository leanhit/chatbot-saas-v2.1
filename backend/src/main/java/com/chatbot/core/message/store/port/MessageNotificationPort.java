package com.chatbot.core.message.store.port;

import java.util.Map;

public interface MessageNotificationPort {

    void broadcastToTenant(Long tenantId, Map<String, Object> notification);

    void sendEscalationEmail(ConversationNotificationData conversation, int tierLevel, String tierName);

    void sendSlaBreachEmail(ConversationNotificationData conversation, long expectedSeconds, long actualSeconds);

    void sendEscalationSlackAlert(ConversationNotificationData conversation, int tierLevel, String tierName);

    void sendSlaBreachSlackAlert(ConversationNotificationData conversation, long expectedSeconds, long actualSeconds);
}
