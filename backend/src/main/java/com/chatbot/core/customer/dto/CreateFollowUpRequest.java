package com.chatbot.core.customer.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

/**
 * Tạo follow-up task. {@code dueAt} là UTC LocalDateTime (ISO-8601, không offset).
 */
public record CreateFollowUpRequest(
        @NotNull Long customerProfileId,
        @NotNull LocalDateTime dueAt,
        @NotBlank @Size(max = 300) String title,
        @Size(max = 2000) String note,
        Long assignedAgentId
) {}
