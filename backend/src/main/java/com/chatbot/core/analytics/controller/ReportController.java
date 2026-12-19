package com.chatbot.core.analytics.controller;

import com.chatbot.core.analytics.model.CustomReport;
import com.chatbot.core.analytics.model.ReportSchedule;
import com.chatbot.core.analytics.dto.CustomReportRequest;
import com.chatbot.core.analytics.dto.CustomReportResponse;
import com.chatbot.core.analytics.dto.ReportScheduleRequest;
import com.chatbot.core.analytics.dto.ReportScheduleResponse;
import com.chatbot.core.analytics.service.ReportScheduleService;
import com.chatbot.core.analytics.service.ReportService;
import com.chatbot.core.tenant.infra.TenantContext;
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
    private final com.chatbot.core.analytics.mapper.ReportMapper reportMapper;

    // ---------- Reports ----------

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'SUPERVISOR')")
    public ResponseEntity<ApiResponse<List<com.chatbot.core.analytics.dto.CustomReportResponse>>> listReports() {
        Long tenantId = TenantContext.getTenantId();
        if (tenantId == null) return ResponseEntity.badRequest().body(ApiResponse.error("Tenant context missing"));
        return ResponseEntity.ok(ApiResponse.success(reportService.listReports(tenantId).stream()
                .map(reportMapper::toResponse).toList()));
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<ApiResponse<CustomReportResponse>> createReport(@Valid @RequestBody CustomReportRequest request) {
        Long tenantId = TenantContext.getTenantId();
        if (tenantId == null) return ResponseEntity.badRequest().body(ApiResponse.error("Tenant context missing"));
        CustomReport report = new CustomReport();
        report.setName(request.name());
        report.setDescription(request.description());
        report.setReportType(request.reportType());
        report.setDateRangeDays(request.dateRangeDays());
        report.setFilters(request.filters());
        return ResponseEntity.ok(ApiResponse.success(reportMapper.toResponse(reportService.createReport(report, tenantId))));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<ApiResponse<CustomReportResponse>> updateReport(@PathVariable Long id, @Valid @RequestBody CustomReportRequest request) {
        Long tenantId = TenantContext.getTenantId();
        if (tenantId == null) return ResponseEntity.badRequest().body(ApiResponse.error("Tenant context missing"));
        CustomReport report = new CustomReport();
        report.setName(request.name());
        report.setDescription(request.description());
        report.setReportType(request.reportType());
        report.setDateRangeDays(request.dateRangeDays());
        report.setFilters(request.filters());
        return ResponseEntity.ok(ApiResponse.success(reportMapper.toResponse(reportService.updateReport(id, report, tenantId))));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<ApiResponse<Map<String, Boolean>>> deleteReport(@PathVariable Long id) {
        Long tenantId = TenantContext.getTenantId();
        if (tenantId == null) return ResponseEntity.badRequest().body(ApiResponse.error("Tenant context missing"));
        reportService.deleteReport(id, tenantId);
        return ResponseEntity.ok(ApiResponse.success(Map.of("deleted", true)));
    }

    @PostMapping("/{id}/generate")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'SUPERVISOR')")
    public ResponseEntity<ApiResponse<Map<String, Object>>> generateReport(@PathVariable Long id) {
        Long tenantId = TenantContext.getTenantId();
        if (tenantId == null) return ResponseEntity.badRequest().body(ApiResponse.error("Tenant context missing"));
        return ResponseEntity.ok(ApiResponse.success(reportService.generateReport(id, tenantId)));
    }

    @GetMapping("/{id}/result")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'SUPERVISOR')")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getReportResult(@PathVariable Long id) {
        Long tenantId = TenantContext.getTenantId();
        if (tenantId == null) return ResponseEntity.badRequest().body(ApiResponse.error("Tenant context missing"));
        return ResponseEntity.ok(ApiResponse.success(reportService.getLatestResult(id, tenantId)));
    }

    // ---------- Schedules ----------

    @GetMapping("/schedules")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<ApiResponse<List<ReportScheduleResponse>>> listSchedules() {
        Long tenantId = TenantContext.getTenantId();
        if (tenantId == null) return ResponseEntity.badRequest().body(ApiResponse.error("Tenant context missing"));
        return ResponseEntity.ok(ApiResponse.success(scheduleService.listSchedules(tenantId).stream()
                .map(reportMapper::toResponse).toList()));
    }

    @PostMapping("/schedules")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<ApiResponse<ReportScheduleResponse>> createSchedule(@Valid @RequestBody ReportScheduleRequest request) {
        Long tenantId = TenantContext.getTenantId();
        if (tenantId == null) return ResponseEntity.badRequest().body(ApiResponse.error("Tenant context missing"));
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
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<ApiResponse<ReportScheduleResponse>> updateSchedule(@PathVariable Long id, @Valid @RequestBody ReportScheduleRequest request) {
        Long tenantId = TenantContext.getTenantId();
        if (tenantId == null) return ResponseEntity.badRequest().body(ApiResponse.error("Tenant context missing"));
        ReportSchedule schedule = new ReportSchedule();
        schedule.setCronExpression(request.cronExpression());
        schedule.setEnabled(request.enabled());
        return ResponseEntity.ok(ApiResponse.success(reportMapper.toResponse(scheduleService.updateSchedule(id, schedule, tenantId))));
    }

    @DeleteMapping("/schedules/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<ApiResponse<Map<String, Boolean>>> deleteSchedule(@PathVariable Long id) {
        Long tenantId = TenantContext.getTenantId();
        if (tenantId == null) return ResponseEntity.badRequest().body(ApiResponse.error("Tenant context missing"));
        scheduleService.deleteSchedule(id, tenantId);
        return ResponseEntity.ok(ApiResponse.success(Map.of("deleted", true)));
    }
}
