package com.chatbot.core.analytics.dto;

import lombok.Builder;
import java.time.LocalDateTime;

@Builder
public record ReportScheduleResponse(
        Long id,
        Long reportId,
        String cronExpression,
        Boolean enabled,
        LocalDateTime nextRunAt,
        LocalDateTime lastRunAt,
        String lastRunStatus,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}
