package com.chatbot.core.customer.dto;

import com.chatbot.core.customer.model.FollowUpStatus;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

/**
 * Cập nhật follow-up. Field null = giữ nguyên.
 * {@code status} dùng cho complete/cancel qua PATCH; có thể truyền trực tiếp.
 */
public record UpdateFollowUpRequest(
        @Size(max = 300) String title,
        @Size(max = 2000) String note,
        LocalDateTime dueAt,
        Long assignedAgentId,
        FollowUpStatus status
) {}
