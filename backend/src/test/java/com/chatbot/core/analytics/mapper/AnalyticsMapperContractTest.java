package com.chatbot.core.analytics.mapper;

import com.chatbot.core.analytics.dto.AnalyticsSummaryResponse;
import com.chatbot.core.analytics.dto.CustomReportResponse;
import com.chatbot.core.analytics.dto.FunnelStageResponse;
import com.chatbot.core.analytics.dto.ReportScheduleResponse;
import com.chatbot.core.analytics.model.AnalyticsDailySummary;
import com.chatbot.core.analytics.model.CustomReport;
import com.chatbot.core.analytics.model.FunnelStage;
import com.chatbot.core.analytics.model.ReportSchedule;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class AnalyticsMapperContractTest {

    @Test
    void mapsAnalyticsSummaryContractAndMetrics() {
        LocalDate summaryDate = LocalDate.of(2025, 1, 2);
        LocalDateTime createdAt = LocalDateTime.of(2025, 1, 2, 3, 4, 5);
        AnalyticsDailySummary summary = AnalyticsDailySummary.builder()
                .id(10L)
                .summaryDate(summaryDate)
                .totalConversations(100)
                .newConversations(20)
                .closedConversations(15)
                .totalMessages(500)
                .userMessages(300)
                .botMessages(150)
                .agentMessages(50)
                .escalationsCount(7)
                .avgFirstResponseMinutes(2.5)
                .avgResolutionMinutes(30.0)
                .avgSentimentScore(0.25)
                .negativeSentimentCount(5)
                .aiSuggestionsCount(20)
                .aiSuggestionsAccepted(12)
                .aiSuggestionsRejected(3)
                .metrics(Map.of("satisfaction", 85))
                .build();
        summary.setCreatedAt(createdAt);

        AnalyticsSummaryResponse response = new AnalyticsSummaryMapper().toResponse(summary);

        assertEquals(10L, response.id());
        assertEquals(summaryDate, response.summaryDate());
        assertEquals(100, response.totalConversations());
        assertEquals(500, response.totalMessages());
        assertEquals(2.5, response.avgFirstResponseMinutes());
        assertEquals(Map.of("satisfaction", 85), response.metrics());
        assertEquals(createdAt, response.createdAt());
        assertNull(new AnalyticsSummaryMapper().toResponse(null));
    }

    @Test
    void mapsFunnelStageEnumAndNullBehavior() {
        LocalDateTime createdAt = LocalDateTime.of(2025, 1, 1, 2, 3, 4);
        FunnelStage stage = FunnelStage.builder()
                .id(20L)
                .name("VIP")
                .stageOrder(2)
                .matchType(FunnelStage.MatchType.STATUS)
                .matchValue("ACTIVE")
                .active(true)
                .build();
        stage.setCreatedAt(createdAt);

        FunnelStageResponse response = new FunnelStageMapper().toResponse(stage);

        assertEquals(20L, response.id());
        assertEquals("VIP", response.name());
        assertEquals(2, response.stageOrder());
        assertEquals(FunnelStage.MatchType.STATUS, response.matchType());
        assertEquals("ACTIVE", response.matchValue());
        assertEquals(true, response.active());
        assertEquals(createdAt, response.createdAt());
        assertNull(new FunnelStageMapper().toResponse(null));
    }

    @Test
    void mapsCustomReportAndScheduleContract() {
        LocalDateTime generatedAt = LocalDateTime.of(2025, 2, 1, 1, 2, 3);
        CustomReport report = CustomReport.builder()
                .id(30L)
                .name("Weekly")
                .description("Weekly report")
                .reportType(CustomReport.ReportType.CONVERSATIONS)
                .dateRangeDays(7)
                .filters(Map.of("status", "closed"))
                .lastGeneratedAt(generatedAt)
                .build();
        CustomReportResponse reportResponse = new ReportMapper().toResponse(report);

        assertEquals(30L, reportResponse.id());
        assertEquals("Weekly", reportResponse.name());
        assertEquals(CustomReport.ReportType.CONVERSATIONS, reportResponse.reportType());
        assertEquals(7, reportResponse.dateRangeDays());
        assertEquals(Map.of("status", "closed"), reportResponse.filters());
        assertEquals(generatedAt, reportResponse.lastGeneratedAt());

        LocalDateTime nextRun = LocalDateTime.of(2025, 2, 2, 1, 0, 0);
        ReportSchedule schedule = ReportSchedule.builder()
                .id(40L)
                .reportId(30L)
                .cronExpression("0 0 9 * * *")
                .enabled(true)
                .nextRunAt(nextRun)
                .lastRunStatus("SUCCESS")
                .build();
        ReportScheduleResponse scheduleResponse = new ReportMapper().toResponse(schedule);

        assertEquals(40L, scheduleResponse.id());
        assertEquals(30L, scheduleResponse.reportId());
        assertEquals("0 0 9 * * *", scheduleResponse.cronExpression());
        assertEquals(true, scheduleResponse.enabled());
        assertEquals(nextRun, scheduleResponse.nextRunAt());
        assertEquals("SUCCESS", scheduleResponse.lastRunStatus());
        assertNull(new ReportMapper().toResponse((CustomReport) null));
        assertNull(new ReportMapper().toResponse((ReportSchedule) null));
    }
}
