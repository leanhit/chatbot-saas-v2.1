package com.chatbot.core.customer.dto;

import java.time.LocalDateTime;

/**
 * Follow-up response. Tất cả timestamp là UTC.
 */
public record FollowUpResponse(
        Long id,
        Long customerProfileId,
        String customerName,
        String title,
        String note,
        LocalDateTime dueAt,
        String status,
        Long assignedAgentId,
        String assignedAgentName,
        LocalDateTime completedAt,
        String completedBy,
        LocalDateTime reminderSentAt,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {}
