package com.chatbot.core.message.store.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.chatbot.shared.utils.DateUtils;

import java.time.LocalDateTime;
import java.util.Set;

/**
 * Response DTO for Agent entity (record).
 * Excludes sensitive internal fields and provides clean API response.
 */
public record AgentResponse(

        Long id,
        Long userId,
        String name,
        String email,
        String role,
        String status,
        Integer currentLoad,
        Integer maxConcurrentConversations,
        Set<String> skills,
        String assignmentPreferences,
        Boolean active,
        String bio,
        String phoneNumber,
        String avatarUrl,
        @JsonFormat(pattern = DateUtils.API_DATETIME_FORMAT, timezone = DateUtils.API_TIMEZONE)
        LocalDateTime createdAt,
        @JsonFormat(pattern = DateUtils.API_DATETIME_FORMAT, timezone = DateUtils.API_TIMEZONE)
        LocalDateTime updatedAt,
        @JsonFormat(pattern = DateUtils.API_DATETIME_FORMAT, timezone = DateUtils.API_TIMEZONE)
        LocalDateTime lastActivityAt,
        Long tenantId
) {}
