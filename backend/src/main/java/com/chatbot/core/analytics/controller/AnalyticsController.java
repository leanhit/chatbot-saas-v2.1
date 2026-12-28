package com.chatbot.core.analytics.controller;

import com.chatbot.core.analytics.dto.AnalyticsSummaryResponse;
import com.chatbot.core.analytics.model.AnalyticsDailySummary;
import com.chatbot.core.analytics.model.FunnelStage;
import com.chatbot.core.analytics.service.AnalyticsAggregationService;
import com.chatbot.core.analytics.service.CustomerJourneyService;
import com.chatbot.core.analytics.service.FunnelService;
import com.chatbot.core.kernel.tenant.exception.InsufficientPermissionException;
import com.chatbot.core.kernel.tenant.TenantContext;
import com.chatbot.core.kernel.tenant.TenantPermissionValidator;
import com.chatbot.shared.exceptions.ErrorCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import jakarta.validation.Valid;
import com.chatbot.shared.dto.ApiResponse;

/**
 * Tenant-scoped analytics endpoints (Phase 5).
 * All queries are limited to the current tenant and date range.
 */
@RestController
@RequestMapping("/api/analytics")
@RequiredArgsConstructor
@Slf4j
public class AnalyticsController {

    private final AnalyticsAggregationService aggregationService;
    private final CustomerJourneyService journeyService;
    private final FunnelService funnelService;
    private final TenantPermissionValidator permissionValidator;
    private final com.chatbot.core.analytics.mapper.AnalyticsSummaryMapper analyticsSummaryMapper;
    private final com.chatbot.core.analytics.mapper.FunnelStageMapper funnelStageMapper;

    private Long requireActiveMember() {
        Long tenantId = TenantContext.getTenantId();
        String email = permissionValidator.getCurrentUserEmail();
        if (tenantId == null || email == null || !permissionValidator.isActiveMember(tenantId, email)) {
            throw new InsufficientPermissionException(ErrorCode.CANNOT_ACCESS_TENANT,
                    "Only active tenant members can access analytics");
        }
        return tenantId;
    }

    private Long requireOwnerOrEditor() {
        Long tenantId = TenantContext.getTenantId();
        String email = permissionValidator.getCurrentUserEmail();
        if (tenantId == null || email == null || !permissionValidator.isOwnerOrEditor(tenantId, email)) {
            throw new InsufficientPermissionException(ErrorCode.INSUFFICIENT_PERMISSION,
                    "Only tenant owners or editors can modify analytics configuration");
        }
        return tenantId;
    }

    @GetMapping("/summary")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<AnalyticsSummaryResponse>>> getSummary(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        Long tenantId = requireActiveMember();
        List<AnalyticsSummaryResponse> summaries = aggregationService.getSummary(tenantId, from, to)
            .stream().map(analyticsSummaryMapper::toResponse).toList();
        return ResponseEntity.ok(ApiResponse.success(summaries));
    }

    @GetMapping("/summary/{date}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<AnalyticsSummaryResponse>> getSummaryForDate(
            @PathVariable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        Long tenantId = requireActiveMember();
        return aggregationService.getSummaryForDate(tenantId, date)
            .map(s -> ResponseEntity.ok(ApiResponse.success(analyticsSummaryMapper.toResponse(s))))
            .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping("/aggregate/{date}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<AnalyticsSummaryResponse>> aggregateForDate(
            @PathVariable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        Long tenantId = requireOwnerOrEditor();
        AnalyticsDailySummary summary = aggregationService.aggregateForDate(tenantId, date);
        return ResponseEntity.ok(ApiResponse.success(analyticsSummaryMapper.toResponse(summary)));
    }

    // ---------- Customer journey ----------

    @GetMapping("/journey/{customerProfileId}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<CustomerJourneyService.JourneyEvent>>> getCustomerJourney(@PathVariable Long customerProfileId) {
        Long tenantId = requireActiveMember();
        return ResponseEntity.ok(ApiResponse.success(journeyService.getJourney(customerProfileId, tenantId)));
    }

    // ---------- Funnel ----------

    @GetMapping("/funnel")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<FunnelService.FunnelStageResult>>> getFunnel() {
        Long tenantId = requireActiveMember();
        return ResponseEntity.ok(ApiResponse.success(funnelService.computeFunnel(tenantId)));
    }

    @GetMapping("/funnel/stages")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<com.chatbot.core.analytics.dto.FunnelStageResponse>>> listFunnelStages() {
        Long tenantId = requireActiveMember();
        return ResponseEntity.ok(ApiResponse.success(funnelService.listStages(tenantId).stream()
                .map(funnelStageMapper::toResponse).toList()));
    }

    @PostMapping("/funnel/stages")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<com.chatbot.core.analytics.dto.FunnelStageResponse>> createFunnelStage(@Valid @RequestBody com.chatbot.core.analytics.dto.FunnelStageRequest request) {
        Long tenantId = requireOwnerOrEditor();
        FunnelStage stage = new FunnelStage();
        stage.setName(request.name());
        stage.setStageOrder(request.stageOrder());
        stage.setMatchType(request.matchType());
        stage.setMatchValue(request.matchValue());
        stage.setActive(request.active());
        return ResponseEntity.ok(ApiResponse.success(funnelStageMapper.toResponse(funnelService.createStage(stage, tenantId))));
    }

    @PutMapping("/funnel/stages/{id}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<com.chatbot.core.analytics.dto.FunnelStageResponse>> updateFunnelStage(@PathVariable Long id, @Valid @RequestBody com.chatbot.core.analytics.dto.FunnelStageRequest request) {
        Long tenantId = requireOwnerOrEditor();
        FunnelStage stage = new FunnelStage();
        stage.setName(request.name());
        stage.setStageOrder(request.stageOrder());
        stage.setMatchType(request.matchType());
        stage.setMatchValue(request.matchValue());
        stage.setActive(request.active());
        return ResponseEntity.ok(ApiResponse.success(funnelStageMapper.toResponse(funnelService.updateStage(id, stage, tenantId))));
    }

    @DeleteMapping("/funnel/stages/{id}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<Map<String, Boolean>>> deleteFunnelStage(@PathVariable Long id) {
        Long tenantId = requireOwnerOrEditor();
        funnelService.deleteStage(id, tenantId);
        return ResponseEntity.ok(ApiResponse.success(Map.of("deleted", true)));
    }
}
