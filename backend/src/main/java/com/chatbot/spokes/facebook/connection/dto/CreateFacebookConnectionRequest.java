package com.chatbot.spokes.facebook.connection.dto;

import com.chatbot.spokes.facebook.connection.model.ChatbotProvider;
import jakarta.validation.constraints.NotBlank;
import java.util.UUID;
import java.util.Map;
import lombok.Builder;

@Builder
public record CreateFacebookConnectionRequest(
        @NotBlank(message = "Bot ID is required")
        String botId,
        String botName,
        @NotBlank(message = "Page ID is required")
        String pageId,
        String fanpageUrl,
        String pageAccessToken,
        String userAccessToken,
        String appSecret,
        String verifyToken,
        String urlCallback,
        Boolean isEnabled,
        ChatbotProvider chatbotProvider,
        String connectionName,
        String description,
        Integer priority,
        String connectionType,
        Map<String, Object> config
) {
    public CreateFacebookConnectionRequest {
        if (isEnabled == null) {
            isEnabled = true;
        }
        if (chatbotProvider == null) {
            chatbotProvider = ChatbotProvider.PENNYBOT;
        }
    }
}
