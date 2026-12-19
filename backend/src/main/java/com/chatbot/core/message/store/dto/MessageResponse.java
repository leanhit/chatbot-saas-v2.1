package com.chatbot.core.message.store.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.chatbot.shared.utils.DateUtils;
import java.time.LocalDateTime;

public record MessageResponse(
        Long id,
        Long conversationId,
        String sender,
        String content,
        String rawPayload,
        String messageType,
        String externalMessageId,
        Boolean isRead,
        @JsonFormat(pattern = DateUtils.API_DATETIME_FORMAT, timezone = DateUtils.API_TIMEZONE)
        LocalDateTime sentTime,
        @JsonFormat(pattern = DateUtils.API_DATETIME_FORMAT, timezone = DateUtils.API_TIMEZONE)
        LocalDateTime createdAt,
        @JsonProperty("mine") boolean isMine,
        Long tenantId
) {}
