package com.chatbot.spokes.facebook.connection.mapper;

import com.chatbot.spokes.facebook.connection.dto.FacebookConnectionResponse;
import com.chatbot.spokes.facebook.connection.model.FacebookConnection;
import org.springframework.stereotype.Component;

@Component
public class FacebookConnectionResponseMapper {

    public static final String MASKED_PAGE_ACCESS_TOKEN = "***MASKED***";

    public FacebookConnectionResponse toResponse(FacebookConnection connection) {
        if (connection == null) {
            return null;
        }
        return FacebookConnectionResponse.builder()
                .id(connection.getId())
                .botId(connection.getBotId())
                .botName(connection.getBotName())
                .pageId(connection.getPageId())
                .pageAccessToken(connection.getPageAccessToken() == null
                        ? null
                        : MASKED_PAGE_ACCESS_TOKEN)
                .fanpageUrl(connection.getFanpageUrl())
                .isEnabled(connection.isEnabled())
                .isActive(connection.isActive())
                .createdAt(connection.getCreatedAt())
                .updatedAt(connection.getUpdatedAt())
                .build();
    }
}
