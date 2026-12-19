package com.chatbot.core.webchat.dto;

import com.chatbot.shared.utils.DateUtils;
import com.fasterxml.jackson.annotation.JsonFormat;

import java.time.LocalDateTime;
import java.util.UUID;

public record WebWidgetResponse(
        UUID id,
        String name,
        String publicKey,
        String botId,
        String allowedDomains,
        String welcomeMessage,
        Boolean isActive,
        Boolean isEnabled,
        @JsonFormat(pattern = DateUtils.API_DATETIME_FORMAT, timezone = DateUtils.API_TIMEZONE)
        LocalDateTime createdAt
) {}
