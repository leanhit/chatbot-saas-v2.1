package com.chatbot.core.message.usage.controller;

import com.chatbot.core.message.usage.service.UsageBillingService;
import com.chatbot.core.tenant.infra.TenantContext;
import com.chatbot.shared.dto.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.Map;

@RestController
@RequestMapping("/api/billing/usage")
@RequiredArgsConstructor
public class UsageBillingController {

    private final UsageBillingService usageBillingService;

    @GetMapping("/summary")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<UsageBillingService.UsageSummary>> summary(
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        Long tenantId = TenantContext.getTenantId();
        if (tenantId == null) {
            return ResponseEntity.badRequest().body(ApiResponse.error("Tenant context not found"));
        }
        return ResponseEntity.ok(ApiResponse.success(
                usageBillingService.getSummary(tenantId, from, to)));
    }

    @PostMapping("/events")
    @PreAuthorize("hasAuthority('TENANT_ADMIN') or hasAuthority('BOT_OWNER')")
    public ResponseEntity<ApiResponse<Map<String, Boolean>>> recordEvent(
            @RequestBody UsageEventRequest request) {
        Long tenantId = TenantContext.getTenantId();
        if (tenantId == null) {
            return ResponseEntity.badRequest().body(ApiResponse.error("Tenant context not found"));
        }
        if (request.eventType() == null || request.idempotencyKey() == null) {
            return ResponseEntity.badRequest().body(ApiResponse.error("eventType and idempotencyKey are required"));
        }
        boolean recorded = usageBillingService.recordEvent(
                tenantId, request.conversationId(), request.eventType(),
                request.units(), request.idempotencyKey(), request.metadata());
        return ResponseEntity.ok(ApiResponse.success(Map.of("recorded", recorded)));
    }

    public record UsageEventRequest(
            Long conversationId,
            String eventType,
            long units,
            String idempotencyKey,
            String metadata
    ) {}
}
