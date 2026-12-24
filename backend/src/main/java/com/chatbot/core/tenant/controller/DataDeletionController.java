package com.chatbot.core.tenant.controller;

import com.chatbot.core.tenant.infra.TenantContext;
import com.chatbot.core.tenant.dto.CreateDataDeletionRequest;
import com.chatbot.core.tenant.dto.DataDeletionRequestResponse;
import com.chatbot.core.tenant.model.DataDeletionRequest;
import com.chatbot.core.tenant.service.DataDeletionService;
import com.chatbot.core.tenant.security.TenantAccessGuard;
import com.chatbot.core.tenant.service.TenantPermissionValidator;
import com.chatbot.shared.dto.ApiResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * GDPR data deletion request endpoints (Phase 6).
 * Admin-only. Requests have a 30-day grace period before
 * scheduled auto-processing; admins can also trigger manually.
 */
@RestController
@RequestMapping("/api/tenant/deletion-requests")
@RequiredArgsConstructor
@Slf4j
public class DataDeletionController {

    private final DataDeletionService dataDeletionService;
    private final com.chatbot.core.tenant.mapper.DataDeletionRequestMapper dataDeletionRequestMapper;
    private final TenantAccessGuard tenantAccessGuard;
    private final TenantPermissionValidator permissionValidator;

    @PostMapping
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<DataDeletionRequestResponse>> create(
            @AuthenticationPrincipal org.springframework.security.core.userdetails.UserDetails user,
            @RequestBody CreateDataDeletionRequest body) {
        Long tenantId = TenantContext.getTenantId();
        if (tenantId == null) {
            return ResponseEntity.badRequest().body(ApiResponse.error("Tenant context missing"));
        }
        tenantAccessGuard.requireOwner(tenantId, user.getUsername(), "TENANT_DELETION_REQUEST_CREATE");
        String reason = body.reason() != null ? body.reason() : "";
        DataDeletionRequest request = dataDeletionService.createRequest(
            tenantId, TenantContext.getCurrentTenant(), user.getUsername(), reason);
        return ResponseEntity.ok(ApiResponse.success(dataDeletionRequestMapper.toResponse(request), "Deletion request created"));
    }

    @GetMapping
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<DataDeletionRequestResponse>>> list() {
        Long tenantId = TenantContext.getTenantId();
        if (tenantId == null) {
            return ResponseEntity.badRequest().body(ApiResponse.error("Tenant context missing"));
        }
        tenantAccessGuard.requireOwner(
                tenantId, permissionValidator.getCurrentUserEmail(),
                "TENANT_DELETION_REQUEST_LIST");
        return ResponseEntity.ok(ApiResponse.success(
            dataDeletionService.listRequests(tenantId).stream()
                .map(dataDeletionRequestMapper::toResponse).toList()));
    }

    @PostMapping("/{id}/cancel")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<DataDeletionRequestResponse>> cancel(
            @PathVariable Long id,
            @AuthenticationPrincipal org.springframework.security.core.userdetails.UserDetails user) {
        Long tenantId = TenantContext.getTenantId();
        if (tenantId == null) {
            return ResponseEntity.badRequest().body(ApiResponse.error("Tenant context missing"));
        }
        tenantAccessGuard.requireOwner(tenantId, user.getUsername(), "TENANT_DELETION_REQUEST_CANCEL");
        try {
            DataDeletionRequest request = dataDeletionService.cancelRequest(id, tenantId, user.getUsername());
            return ResponseEntity.ok(ApiResponse.success(dataDeletionRequestMapper.toResponse(request), "Deletion request cancelled"));
        } catch (IllegalArgumentException | IllegalStateException e) {
            return ResponseEntity.badRequest().body(ApiResponse.error(e.getMessage()));
        }
    }

    @PostMapping("/{id}/process")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<DataDeletionRequestResponse>> process(
            @PathVariable Long id,
            @AuthenticationPrincipal org.springframework.security.core.userdetails.UserDetails user) {
        Long tenantId = TenantContext.getTenantId();
        if (tenantId == null) {
            return ResponseEntity.badRequest().body(ApiResponse.error("Tenant context missing"));
        }
        tenantAccessGuard.requireOwner(tenantId, user.getUsername(), "TENANT_DELETION_REQUEST_PROCESS");
        try {
            DataDeletionRequest request = dataDeletionService.processRequest(id, tenantId, user.getUsername());
            return ResponseEntity.ok(ApiResponse.success(dataDeletionRequestMapper.toResponse(request), "Deletion processed: " + request.getStatus()));
        } catch (IllegalArgumentException | IllegalStateException e) {
            return ResponseEntity.badRequest().body(ApiResponse.error(e.getMessage()));
        }
    }
}
