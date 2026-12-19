package com.chatbot.core.analytics.dto;

import lombok.Builder;
import com.chatbot.core.analytics.model.ReportSchedule;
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
