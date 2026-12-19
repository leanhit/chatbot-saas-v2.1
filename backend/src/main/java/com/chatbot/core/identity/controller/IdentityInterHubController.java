package com.chatbot.core.identity.controller;

import lombok.RequiredArgsConstructor;
import com.chatbot.core.identity.dto.CreateTenantInterHubRequest;
import com.chatbot.core.identity.dto.TenantKeyRequest;
import com.chatbot.core.identity.service.TenantGrpcService;
import com.chatbot.core.tenant.grpc.TenantServiceProto.*;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import jakarta.validation.Valid;

import java.util.HashMap;
import java.util.Map;
import com.chatbot.shared.dto.ApiResponse;

@RestController
@RequestMapping("/api/identity-inter-hub")
@Slf4j
public @RequiredArgsConstructor
class IdentityInterHubController {


    private final TenantGrpcService tenantGrpcService;

    /**
     * Identity Hub gọi Tenant Hub để validate tenant
     */
    @PostMapping("/identity/validate-tenant")
    public ResponseEntity<ApiResponse<Map<String, Object>>> validateTenant(
            @Valid @RequestBody TenantKeyRequest request) {
        try {
            String tenantKey = request.tenantKey();
            boolean isValid = tenantGrpcService.validateTenant(tenantKey);
            
            Map<String, Object> response = new HashMap<>();
            response.put("valid", isValid);
            response.put("tenantKey", tenantKey);
            response.put("message", isValid ? "Tenant hợp lệ" : "Tenant không hợp lệ");
            
            return ResponseEntity.ok(ApiResponse.success(response));
        } catch (Exception e) {
            log.error("Lỗi khi validate tenant", e);
            return ResponseEntity.badRequest().body(ApiResponse.error("Request failed"));
        }
    }

    /**
     * Identity Hub gọi Tenant Hub để check tenant exists
     */
    @PostMapping("/identity/check-tenant")
    public ResponseEntity<ApiResponse<Map<String, Object>>> checkTenantExists(
            @Valid @RequestBody TenantKeyRequest request) {
        try {
            String tenantKey = request.tenantKey();
            boolean exists = tenantGrpcService.checkTenantExists(tenantKey);
            
            Map<String, Object> response = new HashMap<>();
            response.put("exists", exists);
            response.put("tenantKey", tenantKey);
            response.put("message", exists ? "Tenant tồn tại" : "Tenant không tồn tại");
            
            return ResponseEntity.ok(ApiResponse.success(response));
        } catch (Exception e) {
            log.error("Lỗi khi check tenant exists", e);
            return ResponseEntity.badRequest().body(ApiResponse.error("Request failed"));
        }
    }

    /**
     * Identity Hub gọi Tenant Hub để get tenant
     */
    @GetMapping("/identity/tenant/{tenantKey}")
    public ResponseEntity<ApiResponse<TenantDetailResponse>> getTenant(@PathVariable String tenantKey) {
        try {
            TenantDetailResponse tenant = tenantGrpcService.getTenant(tenantKey);
            
            if (tenant != null) {
                return ResponseEntity.ok(ApiResponse.success(tenant));
            } else {
                return ResponseEntity.notFound().build();
            }
        } catch (Exception e) {
            log.error("Lỗi khi get tenant", e);
            return ResponseEntity.badRequest().build();
        }
    }

    /**
     * Identity Hub gọi Tenant Hub để list tenants
     */
    @GetMapping("/identity/tenants")
    public ResponseEntity<ApiResponse<ListTenantsResponse>> listTenants(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        try {
            ListTenantsResponse tenants = tenantGrpcService.listTenants(page, size);
            
            if (tenants != null) {
                return ResponseEntity.ok(ApiResponse.success(tenants));
            } else {
                return ResponseEntity.badRequest().build();
            }
        } catch (Exception e) {
            log.error("Lỗi khi list tenants", e);
            return ResponseEntity.badRequest().build();
        }
    }

    /**
     * Identity Hub gọi Tenant Hub để create tenant
     */
    @PostMapping("/identity/create-tenant")
    public ResponseEntity<ApiResponse<TenantResponse>> createTenant(
            @Valid @RequestBody CreateTenantInterHubRequest request) {
        try {
            TenantResponse tenant = tenantGrpcService.createTenant(
                    request.name(),
                    request.description(),
                    request.tenantKey(),
                    request.visibility(),
                    request.ownerEmail());
            
            if (tenant != null) {
                return ResponseEntity.ok(ApiResponse.success(tenant));
            } else {
                return ResponseEntity.badRequest().build();
            }
        } catch (Exception e) {
            log.error("Lỗi khi create tenant", e);
            return ResponseEntity.badRequest().build();
        }
    }
}
