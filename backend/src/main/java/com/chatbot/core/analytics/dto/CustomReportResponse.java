package com.chatbot.core.analytics.dto;

import lombok.Builder;
import com.chatbot.core.analytics.model.CustomReport;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.Map;

@Builder
public record CustomReportResponse(
        Long id,
        String name,
        String description,
        CustomReport.ReportType reportType,
        Integer dateRangeDays,
        Map<String, Object> filters,
        LocalDateTime lastGeneratedAt,
        Map<String, Object> lastResult,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}
