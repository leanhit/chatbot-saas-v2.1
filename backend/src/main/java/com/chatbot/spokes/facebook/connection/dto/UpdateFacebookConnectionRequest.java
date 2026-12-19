package com.chatbot.spokes.facebook.connection.dto;

import com.chatbot.spokes.facebook.connection.model.ChatbotProvider;
import java.util.Map;

public record UpdateFacebookConnectionRequest(
        String botName,
        String botId,
        String pageId,
        String fanpageUrl,
        String pageAccessToken,
        String appSecret,
        String verifyToken,
        String urlCallback,
        Boolean isEnabled,
        Boolean isActive,
        ChatbotProvider chatbotProvider,
        String connectionName,
        String description,
        Integer priority,
        String connectionType,
        Map<String, Object> config
) {}
