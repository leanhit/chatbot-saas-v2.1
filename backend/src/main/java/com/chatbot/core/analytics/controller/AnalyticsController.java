package com.chatbot.core.analytics.controller;

import com.chatbot.core.analytics.dto.AnalyticsSummaryResponse;
import com.chatbot.core.analytics.model.AnalyticsDailySummary;
import com.chatbot.core.analytics.model.FunnelStage;
import com.chatbot.core.analytics.service.AnalyticsAggregationService;
import com.chatbot.core.analytics.service.CustomerJourneyService;
import com.chatbot.core.analytics.service.FunnelService;
import com.chatbot.core.tenant.infra.TenantContext;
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
    private final com.chatbot.core.analytics.mapper.AnalyticsSummaryMapper analyticsSummaryMapper;
    private final com.chatbot.core.analytics.mapper.FunnelStageMapper funnelStageMapper;

    @GetMapping("/summary")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'SUPERVISOR')")
    public ResponseEntity<ApiResponse<List<AnalyticsSummaryResponse>>> getSummary(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        Long tenantId = TenantContext.getTenantId();
        if (tenantId == null) {
            return ResponseEntity.badRequest().body(ApiResponse.error("Tenant context missing"));
        }
        List<AnalyticsSummaryResponse> summaries = aggregationService.getSummary(tenantId, from, to)
            .stream().map(analyticsSummaryMapper::toResponse).toList();
        return ResponseEntity.ok(ApiResponse.success(summaries));
    }

    @GetMapping("/summary/{date}")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'SUPERVISOR')")
    public ResponseEntity<ApiResponse<AnalyticsSummaryResponse>> getSummaryForDate(
            @PathVariable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        Long tenantId = TenantContext.getTenantId();
        if (tenantId == null) {
            return ResponseEntity.badRequest().body(ApiResponse.error("Tenant context missing"));
        }
        return aggregationService.getSummaryForDate(tenantId, date)
            .map(s -> ResponseEntity.ok(ApiResponse.success(analyticsSummaryMapper.toResponse(s))))
            .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping("/aggregate/{date}")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<ApiResponse<AnalyticsSummaryResponse>> aggregateForDate(
            @PathVariable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        Long tenantId = TenantContext.getTenantId();
        if (tenantId == null) {
            return ResponseEntity.badRequest().body(ApiResponse.error("Tenant context missing"));
        }
        AnalyticsDailySummary summary = aggregationService.aggregateForDate(tenantId, date);
        return ResponseEntity.ok(ApiResponse.success(analyticsSummaryMapper.toResponse(summary)));
    }

    // ---------- Customer journey ----------

    @GetMapping("/journey/{customerProfileId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'SUPERVISOR', 'AGENT')")
    public ResponseEntity<ApiResponse<List<CustomerJourneyService.JourneyEvent>>> getCustomerJourney(@PathVariable Long customerProfileId) {
        Long tenantId = TenantContext.getTenantId();
        if (tenantId == null) {
            return ResponseEntity.badRequest().body(ApiResponse.error("Tenant context missing"));
        }
        return ResponseEntity.ok(ApiResponse.success(journeyService.getJourney(customerProfileId, tenantId)));
    }

    // ---------- Funnel ----------

    @GetMapping("/funnel")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'SUPERVISOR')")
    public ResponseEntity<ApiResponse<List<FunnelService.FunnelStageResult>>> getFunnel() {
        Long tenantId = TenantContext.getTenantId();
        if (tenantId == null) {
            return ResponseEntity.badRequest().body(ApiResponse.error("Tenant context missing"));
        }
        return ResponseEntity.ok(ApiResponse.success(funnelService.computeFunnel(tenantId)));
    }

    @GetMapping("/funnel/stages")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<ApiResponse<List<com.chatbot.core.analytics.dto.FunnelStageResponse>>> listFunnelStages() {
        Long tenantId = TenantContext.getTenantId();
        if (tenantId == null) {
            return ResponseEntity.badRequest().body(ApiResponse.error("Tenant context missing"));
        }
        return ResponseEntity.ok(ApiResponse.success(funnelService.listStages(tenantId).stream()
                .map(funnelStageMapper::toResponse).toList()));
    }

    @PostMapping("/funnel/stages")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<ApiResponse<com.chatbot.core.analytics.dto.FunnelStageResponse>> createFunnelStage(@Valid @RequestBody com.chatbot.core.analytics.dto.FunnelStageRequest request) {
        Long tenantId = TenantContext.getTenantId();
        if (tenantId == null) {
            return ResponseEntity.badRequest().body(ApiResponse.error("Tenant context missing"));
        }
        FunnelStage stage = new FunnelStage();
        stage.setName(request.name());
        stage.setStageOrder(request.stageOrder());
        stage.setMatchType(request.matchType());
        stage.setMatchValue(request.matchValue());
        stage.setActive(request.active());
        return ResponseEntity.ok(ApiResponse.success(funnelStageMapper.toResponse(funnelService.createStage(stage, tenantId))));
    }

    @PutMapping("/funnel/stages/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<ApiResponse<com.chatbot.core.analytics.dto.FunnelStageResponse>> updateFunnelStage(@PathVariable Long id, @Valid @RequestBody com.chatbot.core.analytics.dto.FunnelStageRequest request) {
        Long tenantId = TenantContext.getTenantId();
        if (tenantId == null) {
            return ResponseEntity.badRequest().body(ApiResponse.error("Tenant context missing"));
        }
        FunnelStage stage = new FunnelStage();
        stage.setName(request.name());
        stage.setStageOrder(request.stageOrder());
        stage.setMatchType(request.matchType());
        stage.setMatchValue(request.matchValue());
        stage.setActive(request.active());
        return ResponseEntity.ok(ApiResponse.success(funnelStageMapper.toResponse(funnelService.updateStage(id, stage, tenantId))));
    }

    @DeleteMapping("/funnel/stages/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<ApiResponse<Map<String, Boolean>>> deleteFunnelStage(@PathVariable Long id) {
        Long tenantId = TenantContext.getTenantId();
        if (tenantId == null) {
            return ResponseEntity.badRequest().body(ApiResponse.error("Tenant context missing"));
        }
        funnelService.deleteStage(id, tenantId);
        return ResponseEntity.ok(ApiResponse.success(Map.of("deleted", true)));
    }
}
