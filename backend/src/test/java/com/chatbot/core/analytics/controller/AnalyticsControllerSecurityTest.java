package com.chatbot.core.analytics.controller;

import com.chatbot.core.analytics.dto.CustomReportRequest;
import com.chatbot.core.analytics.dto.FunnelStageRequest;
import com.chatbot.core.analytics.dto.ReportScheduleRequest;
import com.chatbot.core.analytics.mapper.AnalyticsSummaryMapper;
import com.chatbot.core.analytics.mapper.FunnelStageMapper;
import com.chatbot.core.analytics.mapper.ReportMapper;
import com.chatbot.core.analytics.service.AnalyticsAggregationService;
import com.chatbot.core.analytics.service.CustomerJourneyService;
import com.chatbot.core.analytics.service.FunnelService;
import com.chatbot.core.analytics.service.ReportScheduleService;
import com.chatbot.core.analytics.service.ReportService;
import com.chatbot.core.kernel.tenant.exception.InsufficientPermissionException;
import com.chatbot.core.kernel.tenant.TenantContext;
import com.chatbot.core.kernel.tenant.TenantPermissionValidator;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

class AnalyticsControllerSecurityTest {

    private TenantPermissionValidator permissionValidator;
    private AnalyticsAggregationService aggregationService;
    private CustomerJourneyService journeyService;
    private FunnelService funnelService;
    private ReportService reportService;
    private ReportScheduleService scheduleService;
    private AnalyticsController analyticsController;
    private ReportController reportController;

    @BeforeEach
    void setUp() {
        permissionValidator = mock(TenantPermissionValidator.class);
        aggregationService = mock(AnalyticsAggregationService.class);
        journeyService = mock(CustomerJourneyService.class);
        funnelService = mock(FunnelService.class);
        reportService = mock(ReportService.class);
        scheduleService = mock(ReportScheduleService.class);
        analyticsController = new AnalyticsController(
                aggregationService, journeyService, funnelService, permissionValidator,
                mock(AnalyticsSummaryMapper.class), mock(FunnelStageMapper.class));
        reportController = new ReportController(
                reportService, scheduleService, permissionValidator, mock(ReportMapper.class));
        TenantContext.setTenantId(1L);
    }

    @AfterEach
    void tearDown() {
        TenantContext.clear();
    }

    @Test
    void rejectsNonActiveMemberEvenIfCallerHoldsPlatformAdminRole() {
        when(permissionValidator.getCurrentUserEmail()).thenReturn("foreign-admin@platform.test");
        when(permissionValidator.isActiveMember(1L, "foreign-admin@platform.test")).thenReturn(false);
        LocalDate today = LocalDate.now();

        assertThrows(InsufficientPermissionException.class, () -> analyticsController.getSummary(today, today));
        assertThrows(InsufficientPermissionException.class, () -> analyticsController.getSummaryForDate(today));
        assertThrows(InsufficientPermissionException.class, () -> analyticsController.getCustomerJourney(1L));
        assertThrows(InsufficientPermissionException.class, () -> analyticsController.getFunnel());
        assertThrows(InsufficientPermissionException.class, () -> analyticsController.listFunnelStages());
        assertThrows(InsufficientPermissionException.class, () -> reportController.listReports());
        assertThrows(InsufficientPermissionException.class, () -> reportController.generateReport(1L));
        assertThrows(InsufficientPermissionException.class, () -> reportController.getReportResult(1L));
        assertThrows(InsufficientPermissionException.class, () -> reportController.listSchedules());

        verifyNoInteractions(aggregationService, journeyService, funnelService, reportService, scheduleService);
    }

    @Test
    void mutationsRequireOwnerOrEditorInTenant() {
        when(permissionValidator.getCurrentUserEmail()).thenReturn("member@tenant1.test");
        when(permissionValidator.isActiveMember(1L, "member@tenant1.test")).thenReturn(true);
        when(permissionValidator.isOwnerOrEditor(1L, "member@tenant1.test")).thenReturn(false);
        LocalDate today = LocalDate.now();

        assertThrows(InsufficientPermissionException.class, () -> analyticsController.aggregateForDate(today));
        assertThrows(InsufficientPermissionException.class, () -> analyticsController.createFunnelStage(mock(FunnelStageRequest.class)));
        assertThrows(InsufficientPermissionException.class, () -> analyticsController.updateFunnelStage(1L, mock(FunnelStageRequest.class)));
        assertThrows(InsufficientPermissionException.class, () -> analyticsController.deleteFunnelStage(1L));
        assertThrows(InsufficientPermissionException.class, () -> reportController.createReport(mock(CustomReportRequest.class)));
        assertThrows(InsufficientPermissionException.class, () -> reportController.updateReport(1L, mock(CustomReportRequest.class)));
        assertThrows(InsufficientPermissionException.class, () -> reportController.deleteReport(1L));
        assertThrows(InsufficientPermissionException.class, () -> reportController.createSchedule(mock(ReportScheduleRequest.class)));
        assertThrows(InsufficientPermissionException.class, () -> reportController.updateSchedule(1L, mock(ReportScheduleRequest.class)));
        assertThrows(InsufficientPermissionException.class, () -> reportController.deleteSchedule(1L));

        verifyNoInteractions(aggregationService, journeyService, funnelService, reportService, scheduleService);
    }
}
