package com.chatbot.core.message.store.dto;

import com.chatbot.shared.utils.DateUtils;
import com.fasterxml.jackson.annotation.JsonFormat;
import java.time.LocalDateTime;
import java.util.UUID;

public record ConversationResponse(
        Long id,
        UUID connectionId,
        String ownerId,
        String externalUserId,
        String userName,
        String userAvatar,
        String status,
        String channel,
        String tags,
        Long lastMessageId,
        Long agentAssignedId,
        Boolean isClosedByAgent,
        Boolean isTakenOverByAgent,
        String lastMessageContent,
        Boolean hasUnreadMessages,
        Integer userSatisfactionRating,
        String resolutionStatus,
        @JsonFormat(pattern = DateUtils.API_DATETIME_FORMAT, timezone = DateUtils.API_TIMEZONE)
        LocalDateTime resolutionTime,
        @JsonFormat(pattern = DateUtils.API_DATETIME_FORMAT, timezone = DateUtils.API_TIMEZONE)
        LocalDateTime updatedAt,
        @JsonFormat(pattern = DateUtils.API_DATETIME_FORMAT, timezone = DateUtils.API_TIMEZONE)
        LocalDateTime createdAt,
        Long tenantId,
        String connectionStatus,
        String connectionName
) {}
