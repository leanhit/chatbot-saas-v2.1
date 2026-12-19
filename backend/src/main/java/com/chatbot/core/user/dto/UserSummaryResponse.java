package com.chatbot.core.user.dto;

import lombok.Builder;

/**
 * Basic user summary for list responses
 */
@Builder
public record UserSummaryResponse(
        Long id,
        String email,
        String systemRole,
        Boolean isActive,
        java.time.LocalDateTime createdAt
) {}
