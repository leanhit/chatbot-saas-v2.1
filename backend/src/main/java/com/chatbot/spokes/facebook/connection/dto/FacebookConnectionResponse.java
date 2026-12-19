// src/main/java/com/chatbot/connection/dto/FacebookConnectionResponse.java

package com.chatbot.spokes.facebook.connection.dto;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.chatbot.shared.utils.DateUtils;
import java.time.LocalDateTime;
import java.util.UUID;
import lombok.Builder;

@Builder
public record FacebookConnectionResponse(
        UUID id,
        String botId,
        String botName,
        String pageId,
        String fanpageUrl,
        String pageAccessToken,
        boolean isEnabled,
        boolean isActive,
        @JsonFormat(pattern = DateUtils.STANDARD_JSON_FORMAT, timezone = DateUtils.STANDARD_TIMEZONE)
        LocalDateTime createdAt,
        @JsonFormat(pattern = DateUtils.STANDARD_JSON_FORMAT, timezone = DateUtils.STANDARD_TIMEZONE)
        LocalDateTime updatedAt
) {}
