// src/main/java/com/chatbot/chatHub/facebook/autoConnect/dto/AutoConnectResponse.java

package com.chatbot.spokes.facebook.autoconnect.dto;

import java.util.List;
import lombok.Builder;

@Builder
public record AutoConnectResponse(
        boolean isSuccess,
        String message,
        List<String> connectedPages,
        List<String> reactivatedPages,
        List<String> inactivePages,
        List<ConnectionError> errors
) {}
