package com.chatbot.core.tenant.controller;

import com.chatbot.core.tenant.infra.TenantContext;
import com.chatbot.core.tenant.service.DataExportService;
import com.chatbot.core.tenant.security.TenantAccessGuard;
import com.chatbot.core.tenant.service.TenantPermissionValidator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.Map;
import com.chatbot.shared.utils.DateUtils;
import com.chatbot.shared.dto.ApiResponse;

/**
 * GDPR data export endpoints (Phase 6).
 * Admin-only: exports all tenant-owned data as JSON.
 */
@RestController
@RequestMapping("/api/tenant/export")
@RequiredArgsConstructor
@Slf4j
public class DataExportController {

    private final DataExportService dataExportService;
    private final TenantAccessGuard tenantAccessGuard;
    private final TenantPermissionValidator permissionValidator;

    @GetMapping("/data")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<String>> exportTenantData() {
        Long tenantId = TenantContext.getTenantId();
        if (tenantId == null) {
            return ResponseEntity.badRequest().body(ApiResponse.error("Tenant context missing"));
        }
        tenantAccessGuard.requireOwner(
                tenantId, permissionValidator.getCurrentUserEmail(), "TENANT_DATA_EXPORT");
        try {
            String json = dataExportService.exportTenantData(tenantId);
            String filename = "tenant-" + tenantId + "-export-" + LocalDate.now(DateUtils.UTC_ZONE) + ".json";
            return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                .contentType(MediaType.APPLICATION_JSON)
                .body(ApiResponse.success(json));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.notFound().build();
        } catch (Exception e) {
            log.error("[DataExport] Export failed for tenant {}: {}", tenantId, e.getMessage(), e);
            return ResponseEntity.internalServerError()
                .body(ApiResponse.error("Export failed"));
        }
    }
}
