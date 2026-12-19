package com.chatbot.core.webchat.dto;

import com.chatbot.shared.utils.DateUtils;
import com.fasterxml.jackson.annotation.JsonFormat;

import java.time.LocalDateTime;

public record WebChatMessageResponse(
        Long id,
        String sender,
        String content,
        String messageType,
        @JsonFormat(pattern = DateUtils.API_DATETIME_FORMAT, timezone = DateUtils.API_TIMEZONE)
        LocalDateTime createdAt
) {}
