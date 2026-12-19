package com.chatbot.core.analytics.dto;

import lombok.Builder;
import jakarta.validation.constraints.NotBlank;

@Builder
public record ReportScheduleRequest(
        Long reportId,
        @NotBlank(message = "cronExpression is required")
        String cronExpression,
        Boolean enabled
) {}
