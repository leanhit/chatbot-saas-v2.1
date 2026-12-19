package com.chatbot.spokes.facebook.mapper;

import com.chatbot.spokes.facebook.connection.model.FacebookConnection;
import com.chatbot.spokes.facebook.dto.FacebookConnectionPayload;
import org.springframework.stereotype.Component;

@Component
public class FacebookConnectionMapper {

    public FacebookConnectionPayload toPayload(FacebookConnection connection) {
        if (connection == null) {
            return null;
        }
        return new FacebookConnectionPayload(
                connection.getId(),
                connection.getTenantId(),
                connection.getBotId(),
                connection.getBotName(),
                connection.getPageId(),
                connection.getOwnerId(),
                connection.getPageAccessToken(),
                connection.isActive(),
                connection.isEnabled(),
                connection.getCreatedAt(),
                connection.getUpdatedAt()
        );
    }
}
