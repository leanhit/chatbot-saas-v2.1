// src/main/java/com/chatbot/webHub/facebook/autoConnect/dto/FbAutoConnectRequest.java

package com.chatbot.spokes.facebook.autoconnect.dto;

import jakarta.validation.constraints.NotBlank;

public record CreateFbAutoConnectRequest(
        @NotBlank(message = "botId cannot be blank")
        String botId,
        @NotBlank(message = "userAccessToken cannot be blank")
        String userAccessToken
) {}
