package com.chatbot.core.customer.report.controller;

import com.chatbot.core.customer.report.dto.AgentWorkloadItem;
import com.chatbot.core.customer.report.dto.CrmOverviewResponse;
import com.chatbot.core.customer.report.dto.LeadConversionResponse;
import com.chatbot.core.customer.report.dto.ResponseTimesResponse;
import com.chatbot.core.customer.report.service.CrmReportService;
import com.chatbot.core.customer.report.service.CrmReportService.Period;
import com.chatbot.core.kernel.tenant.TenantContext;
import com.chatbot.core.kernel.tenant.TenantPermissionValidator;
import com.chatbot.core.kernel.tenant.exception.InsufficientPermissionException;
import com.chatbot.shared.dto.ApiResponse;
import com.chatbot.shared.exceptions.ErrorCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

/**
 * CRM report endpoints (Epic 2.5) — tenant-scoped, active member read.
 * Tất cả endpoint nhận from/to (ISO date) và validate period.
 */
@RestController
@RequestMapping("/api/crm-reports")
@RequiredArgsConstructor
@Slf4j
public class CrmReportController {

    private final CrmReportService crmReportService;
    private final TenantPermissionValidator permissionValidator;

    private Long requireTenantAndMember() {
        Long tenantId = TenantContext.getTenantId();
        String email;
        try {
            email = permissionValidator.getCurrentUserEmail();
        } catch (Exception e) {
            throw new InsufficientPermissionException(ErrorCode.USER_NOT_AUTHENTICATED,
                    "User not authenticated");
        }
        if (tenantId == null || !permissionValidator.isActiveMember(tenantId, email)) {
            throw new InsufficientPermissionException(ErrorCode.INSUFFICIENT_PERMISSION,
                    "Only active tenant members can view CRM reports");
        }
        return tenantId;
    }

    private Period period(LocalDate from, LocalDate to) {
        // IllegalArgumentException → GlobalExceptionHandler trả 400
        return crmReportService.validatePeriod(from, to);
    }

    /** Conversation count theo channel/status/resolution trong period. */
    @GetMapping("/overview")
    public ResponseEntity<ApiResponse<CrmOverviewResponse>> overview(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        Long tenantId = requireTenantAndMember();
        return ResponseEntity.ok(ApiResponse.success(
                crmReportService.overview(tenantId, period(from, to))));
    }

    /** Lead conversion theo pipeline stage. */
    @GetMapping("/lead-conversion")
    public ResponseEntity<ApiResponse<LeadConversionResponse>> leadConversion(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        Long tenantId = requireTenantAndMember();
        return ResponseEntity.ok(ApiResponse.success(
                crmReportService.leadConversion(tenantId, period(from, to))));
    }

    /** First response time (agent/bot) và resolution time. */
    @GetMapping("/response-times")
    public ResponseEntity<ApiResponse<ResponseTimesResponse>> responseTimes(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        Long tenantId = requireTenantAndMember();
        return ResponseEntity.ok(ApiResponse.success(
                crmReportService.responseTimes(tenantId, period(from, to))));
    }

    /** Agent workload + leaderboard (sort theo resolvedCount desc). */
    @GetMapping("/agent-workload")
    public ResponseEntity<ApiResponse<List<AgentWorkloadItem>>> agentWorkload(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        Long tenantId = requireTenantAndMember();
        return ResponseEntity.ok(ApiResponse.success(
                crmReportService.agentWorkload(tenantId, period(from, to))));
    }

    /** Export conversations ra CSV (sync, cap 10k dòng). */
    @GetMapping("/export.csv")
    public ResponseEntity<String> exportCsv(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        Long tenantId = requireTenantAndMember();
        String csv = crmReportService.exportConversationsCsv(tenantId, period(from, to));
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=crm-report-" + from + "-" + to + ".csv")
                .contentType(MediaType.parseMediaType("text/csv"))
                .body(csv);
    }
}
