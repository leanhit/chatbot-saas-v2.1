package com.chatbot.core.analytics.mapper;

import com.chatbot.core.analytics.dto.CustomReportResponse;
import com.chatbot.core.analytics.dto.ReportScheduleResponse;
import com.chatbot.core.analytics.model.CustomReport;
import com.chatbot.core.analytics.model.ReportSchedule;
import org.springframework.stereotype.Component;

/**
 * Mapping CustomReport/ReportSchedule → response DTOs.
 */
@Component
public class ReportMapper {

    public CustomReportResponse toResponse(CustomReport r) {
        if (r == null) return null;
        return new CustomReportResponse(
                r.getId(), r.getName(), r.getDescription(), r.getReportType(),
                r.getDateRangeDays(), r.getFilters(), r.getLastGeneratedAt(),
                r.getLastResult(), r.getCreatedAt(), r.getUpdatedAt());
    }

    public ReportScheduleResponse toResponse(ReportSchedule s) {
        if (s == null) return null;
        return new ReportScheduleResponse(
                s.getId(), s.getReportId(), s.getCronExpression(), s.getEnabled(),
                s.getNextRunAt(), s.getLastRunAt(), s.getLastRunStatus(),
                s.getCreatedAt(), s.getUpdatedAt());
    }
}
