package com.chatbot.core.tenant.professional.controller;

import com.chatbot.core.tenant.professional.dto.TenantProfessionalRequest;
import com.chatbot.core.tenant.professional.dto.TenantProfessionalResponse;
import com.chatbot.core.tenant.professional.service.TenantProfessionalService;
import com.chatbot.core.tenant.model.Tenant;
import com.chatbot.core.tenant.repository.TenantRepository;
import com.chatbot.core.tenant.exception.TenantNotFoundException;
import com.chatbot.core.kernel.tenant.exception.InsufficientPermissionException;
import com.chatbot.core.kernel.tenant.TenantContext;
import com.chatbot.core.kernel.tenant.TenantPermissionValidator;
import com.chatbot.core.kernel.tenant.TenantAccessGuard;
import com.chatbot.shared.exceptions.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import com.chatbot.shared.dto.ApiResponse;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/tenant")
@RequiredArgsConstructor
public class TenantProfessionalController {

    private final TenantProfessionalService tenantProfessionalService;
    private final TenantRepository tenantRepository;
    private final TenantPermissionValidator permissionValidator;
    private final TenantAccessGuard tenantAccessGuard;

    private Tenant resolveTenantForRead(String tenantKey) {
        Tenant tenant = tenantRepository.findByTenantKey(tenantKey)
                .orElseThrow(() -> new TenantNotFoundException("Tenant not found with key: " + tenantKey));
        Long contextTenantId = TenantContext.getTenantId();
        if (contextTenantId == null || !contextTenantId.equals(tenant.getId())) {
            throw new InsufficientPermissionException(ErrorCode.CANNOT_ACCESS_TENANT,
                    "Tenant key does not match current tenant");
        }
        tenantAccessGuard.requireActiveMember(
                tenant.getId(), permissionValidator.getCurrentUserEmail(), "TENANT_PROFESSIONAL_READ");
        return tenant;
    }

    private Tenant resolveTenantForWrite(String tenantKey) {
        Tenant tenant = resolveTenantForRead(tenantKey);
        String email = permissionValidator.getCurrentUserEmail();
        tenantAccessGuard.requireOwnerOrEditor(tenant.getId(), email, "TENANT_PROFESSIONAL_WRITE");
        return tenant;
    }

    @GetMapping("/professional/{tenantKey}")
    public ResponseEntity<ApiResponse<TenantProfessionalResponse>> getProfessional(
            @PathVariable String tenantKey
    ) {
        Tenant tenant = resolveTenantForRead(tenantKey);
        
        TenantProfessionalResponse response = tenantProfessionalService.getProfessional(tenant.getId());
        if (response == null) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok(ApiResponse.success(response));
    }

    @PutMapping("/professional/{tenantKey}")
    public ResponseEntity<ApiResponse<TenantProfessionalResponse>> updateProfessional(
            @PathVariable String tenantKey,
            @Valid @RequestBody TenantProfessionalRequest request
    ) {
        Tenant tenant = resolveTenantForWrite(tenantKey);
        
        return ResponseEntity.ok(ApiResponse.success(
                tenantProfessionalService.upsertProfessional(tenant.getId(), request)
        ));
    }

    @DeleteMapping("/professional/{tenantKey}")
    public ResponseEntity<Void> deleteProfessional(
            @PathVariable String tenantKey
    ) {
        Tenant tenant = resolveTenantForWrite(tenantKey);
        
        tenantProfessionalService.deleteProfessional(tenant.getId());
        return ResponseEntity.noContent().build();
    }
}
