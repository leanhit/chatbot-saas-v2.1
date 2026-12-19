package com.chatbot.core.webchat.mapper;

import com.chatbot.core.message.store.model.Message;
import com.chatbot.core.webchat.dto.WebChatMessageResponse;
import com.chatbot.core.webchat.dto.WebWidgetResponse;
import com.chatbot.core.webchat.model.WebWidgetConnection;
import org.springframework.stereotype.Component;

@Component
public class WebChatMapper {

    public WebWidgetResponse toWidgetResponse(WebWidgetConnection connection) {
        if (connection == null) {
            return null;
        }
        return new WebWidgetResponse(
                connection.getId(),
                connection.getName(),
                connection.getPublicKey(),
                connection.getBotId(),
                connection.getAllowedDomains(),
                connection.getWelcomeMessage(),
                connection.getIsActive(),
                connection.getIsEnabled(),
                connection.getCreatedAt()
        );
    }

    public WebChatMessageResponse toMessageResponse(Message message) {
        return new WebChatMessageResponse(
                message.getId(),
                message.getSender(),
                message.getContent(),
                message.getMessageType(),
                message.getCreatedAt()
        );
    }
}
