package com.chatbot.core.notification.adapter;

import com.chatbot.core.message.store.port.ConversationNotificationData;
import com.chatbot.core.message.store.port.MessageNotificationPort;
import com.chatbot.core.notification.email.AgentEmailNotificationService;
import com.chatbot.core.notification.slack.SlackNotificationService;
import com.chatbot.core.notification.websocket.NotificationWebSocketHandler;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
@RequiredArgsConstructor
public class MessageNotificationAdapter implements MessageNotificationPort {

    private final NotificationWebSocketHandler notificationWebSocketHandler;
    private final AgentEmailNotificationService agentEmailNotificationService;
    private final SlackNotificationService slackNotificationService;

    @Override
    public void broadcastToTenant(Long tenantId, Map<String, Object> notification) {
        notificationWebSocketHandler.broadcastToTenant(tenantId, notification);
    }

    @Override
    public void sendEscalationEmail(ConversationNotificationData conversation, int tierLevel, String tierName) {
        agentEmailNotificationService.sendEscalationNotification(conversation, tierLevel, tierName);
    }

    @Override
    public void sendSlaBreachEmail(ConversationNotificationData conversation, long expectedSeconds, long actualSeconds) {
        agentEmailNotificationService.sendSLABreachNotification(conversation, expectedSeconds, actualSeconds);
    }

    @Override
    public void sendEscalationSlackAlert(ConversationNotificationData conversation, int tierLevel, String tierName) {
        slackNotificationService.sendEscalationAlert(conversation, tierLevel, tierName);
    }

    @Override
    public void sendSlaBreachSlackAlert(ConversationNotificationData conversation, long expectedSeconds, long actualSeconds) {
        slackNotificationService.sendSLABreachAlert(conversation, expectedSeconds, actualSeconds);
    }
}
