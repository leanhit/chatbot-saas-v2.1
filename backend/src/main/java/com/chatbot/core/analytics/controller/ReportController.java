package com.chatbot.core.analytics.controller;

import com.chatbot.core.analytics.model.CustomReport;
import com.chatbot.core.analytics.model.ReportSchedule;
import com.chatbot.core.analytics.dto.CustomReportRequest;
import com.chatbot.core.analytics.dto.CustomReportResponse;
import com.chatbot.core.analytics.dto.ReportScheduleRequest;
import com.chatbot.core.analytics.dto.ReportScheduleResponse;
import com.chatbot.core.analytics.service.ReportScheduleService;
import com.chatbot.core.analytics.service.ReportService;
import com.chatbot.core.kernel.tenant.exception.InsufficientPermissionException;
import com.chatbot.core.kernel.tenant.TenantContext;
import com.chatbot.core.kernel.tenant.TenantPermissionValidator;
import com.chatbot.shared.exceptions.ErrorCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import jakarta.validation.Valid;
import com.chatbot.shared.dto.ApiResponse;

/**
 * Custom reports + schedules. All operations tenant-scoped.
 */
@RestController
@RequestMapping("/api/reports")
@RequiredArgsConstructor
@Slf4j
public class ReportController {

    private final ReportService reportService;
    private final ReportScheduleService scheduleService;
    private final TenantPermissionValidator permissionValidator;
    private final com.chatbot.core.analytics.mapper.ReportMapper reportMapper;

    private Long requireActiveMember() {
        Long tenantId = TenantContext.getTenantId();
        String email = permissionValidator.getCurrentUserEmail();
        if (tenantId == null || email == null || !permissionValidator.isActiveMember(tenantId, email)) {
            throw new InsufficientPermissionException(ErrorCode.CANNOT_ACCESS_TENANT,
                    "Only active tenant members can access reports");
        }
        return tenantId;
    }

    private Long requireOwnerOrEditor() {
        Long tenantId = TenantContext.getTenantId();
        String email = permissionValidator.getCurrentUserEmail();
        if (tenantId == null || email == null || !permissionValidator.isOwnerOrEditor(tenantId, email)) {
            throw new InsufficientPermissionException(ErrorCode.INSUFFICIENT_PERMISSION,
                    "Only tenant owners or editors can modify reports");
        }
        return tenantId;
    }

    // ---------- Reports ----------

    @GetMapping
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<com.chatbot.core.analytics.dto.CustomReportResponse>>> listReports() {
        Long tenantId = requireActiveMember();
        return ResponseEntity.ok(ApiResponse.success(reportService.listReports(tenantId).stream()
                .map(reportMapper::toResponse).toList()));
    }

    @PostMapping
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<CustomReportResponse>> createReport(@Valid @RequestBody CustomReportRequest request) {
        Long tenantId = requireOwnerOrEditor();
        CustomReport report = new CustomReport();
        report.setName(request.name());
        report.setDescription(request.description());
        report.setReportType(request.reportType());
        report.setDateRangeDays(request.dateRangeDays());
        report.setFilters(request.filters());
        return ResponseEntity.ok(ApiResponse.success(reportMapper.toResponse(reportService.createReport(report, tenantId))));
    }

    @PutMapping("/{id}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<CustomReportResponse>> updateReport(@PathVariable Long id, @Valid @RequestBody CustomReportRequest request) {
        Long tenantId = requireOwnerOrEditor();
        CustomReport report = new CustomReport();
        report.setName(request.name());
        report.setDescription(request.description());
        report.setReportType(request.reportType());
        report.setDateRangeDays(request.dateRangeDays());
        report.setFilters(request.filters());
        return ResponseEntity.ok(ApiResponse.success(reportMapper.toResponse(reportService.updateReport(id, report, tenantId))));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<Map<String, Boolean>>> deleteReport(@PathVariable Long id) {
        Long tenantId = requireOwnerOrEditor();
        reportService.deleteReport(id, tenantId);
        return ResponseEntity.ok(ApiResponse.success(Map.of("deleted", true)));
    }

    @PostMapping("/{id}/generate")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<Map<String, Object>>> generateReport(@PathVariable Long id) {
        Long tenantId = requireActiveMember();
        return ResponseEntity.ok(ApiResponse.success(reportService.generateReport(id, tenantId)));
    }

    @GetMapping("/{id}/result")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getReportResult(@PathVariable Long id) {
        Long tenantId = requireActiveMember();
        return ResponseEntity.ok(ApiResponse.success(reportService.getLatestResult(id, tenantId)));
    }

    // ---------- Schedules ----------

    @GetMapping("/schedules")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<ReportScheduleResponse>>> listSchedules() {
        Long tenantId = requireActiveMember();
        return ResponseEntity.ok(ApiResponse.success(scheduleService.listSchedules(tenantId).stream()
                .map(reportMapper::toResponse).toList()));
    }

    @PostMapping("/schedules")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<ReportScheduleResponse>> createSchedule(@Valid @RequestBody ReportScheduleRequest request) {
        Long tenantId = requireOwnerOrEditor();
        if (request.reportId() == null) {
            return ResponseEntity.badRequest().body(ApiResponse.error("reportId is required"));
        }
        ReportSchedule schedule = new ReportSchedule();
        schedule.setReportId(request.reportId());
        schedule.setCronExpression(request.cronExpression());
        schedule.setEnabled(request.enabled());
        return ResponseEntity.ok(ApiResponse.success(reportMapper.toResponse(scheduleService.createSchedule(schedule, tenantId))));
    }

    @PutMapping("/schedules/{id}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<ReportScheduleResponse>> updateSchedule(@PathVariable Long id, @Valid @RequestBody ReportScheduleRequest request) {
        Long tenantId = requireOwnerOrEditor();
        ReportSchedule schedule = new ReportSchedule();
        schedule.setCronExpression(request.cronExpression());
        schedule.setEnabled(request.enabled());
        return ResponseEntity.ok(ApiResponse.success(reportMapper.toResponse(scheduleService.updateSchedule(id, schedule, tenantId))));
    }

    @DeleteMapping("/schedules/{id}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<Map<String, Boolean>>> deleteSchedule(@PathVariable Long id) {
        Long tenantId = requireOwnerOrEditor();
        scheduleService.deleteSchedule(id, tenantId);
        return ResponseEntity.ok(ApiResponse.success(Map.of("deleted", true)));
    }
}
