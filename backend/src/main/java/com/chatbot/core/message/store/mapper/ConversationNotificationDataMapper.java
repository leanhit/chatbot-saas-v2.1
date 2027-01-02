package com.chatbot.core.message.store.mapper;

import com.chatbot.core.message.store.model.Conversation;
import com.chatbot.core.message.store.port.ConversationNotificationData;
import org.springframework.stereotype.Component;

@Component
public class ConversationNotificationDataMapper {

    public ConversationNotificationData toNotificationData(Conversation conversation) {
        return new ConversationNotificationData(
                conversation.getId(),
                conversation.getUserName(),
                conversation.getExternalUserId(),
                conversation.getCustomerTier(),
                conversation.getSlaBreachCount());
    }
}
