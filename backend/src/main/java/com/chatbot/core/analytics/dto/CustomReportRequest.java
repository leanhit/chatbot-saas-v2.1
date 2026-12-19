package com.chatbot.core.analytics.dto;

import lombok.Builder;
import com.chatbot.core.analytics.model.CustomReport;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.Map;

@Builder
public record CustomReportRequest(
        @NotBlank(message = "name is required")
        String name,
        String description,
        @NotNull(message = "reportType is required")
        CustomReport.ReportType reportType,
        @Min(value = 1, message = "dateRangeDays must be >= 1")
        @Max(value = 365, message = "dateRangeDays must be <= 365")
        Integer dateRangeDays,
        Map<String, Object> filters
) {}
