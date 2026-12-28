package com.chatbot.core.message.usage.controller;

import com.chatbot.core.message.usage.service.UsageBillingService;
import com.chatbot.core.kernel.tenant.exception.InsufficientPermissionException;
import com.chatbot.core.kernel.tenant.TenantContext;
import com.chatbot.core.kernel.tenant.TenantPermissionValidator;
import com.chatbot.shared.dto.ApiResponse;
import com.chatbot.shared.exceptions.ErrorCode;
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
    private final TenantPermissionValidator permissionValidator;

    private Long requireActiveMember() {
        Long tenantId = TenantContext.getTenantId();
        String email = permissionValidator.getCurrentUserEmail();
        if (tenantId == null || email == null || !permissionValidator.isActiveMember(tenantId, email)) {
            throw new InsufficientPermissionException(ErrorCode.CANNOT_ACCESS_TENANT,
                    "Only active tenant members can view usage billing");
        }
        return tenantId;
    }

    private Long requireOwner() {
        Long tenantId = TenantContext.getTenantId();
        String email = permissionValidator.getCurrentUserEmail();
        if (tenantId == null || email == null || !permissionValidator.isOwner(tenantId, email)) {
            throw new InsufficientPermissionException(ErrorCode.INSUFFICIENT_PERMISSION,
                    "Only tenant owner can record billing usage events");
        }
        return tenantId;
    }

    @GetMapping("/summary")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<UsageBillingService.UsageSummary>> summary(
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        Long tenantId = requireActiveMember();
        return ResponseEntity.ok(ApiResponse.success(
                usageBillingService.getSummary(tenantId, from, to)));
    }

    @PostMapping("/events")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<Map<String, Boolean>>> recordEvent(
            @RequestBody UsageEventRequest request) {
        Long tenantId = requireOwner();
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
