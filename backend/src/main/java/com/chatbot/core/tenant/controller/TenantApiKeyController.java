package com.chatbot.core.tenant.controller;

import com.chatbot.core.tenant.dto.CreateTenantApiKeyRequest;
import com.chatbot.core.tenant.dto.TenantApiKeyCreatedResponse;
import com.chatbot.core.tenant.dto.TenantApiKeyResponse;
import com.chatbot.core.tenant.service.TenantApiKeyService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import com.chatbot.shared.dto.ApiResponse;

/**
 * Tenant API key management (JWT-authenticated admin surface).
 */
@RestController
@RequestMapping("/api/tenant/api-keys")
@RequiredArgsConstructor
public class TenantApiKeyController {

    private final TenantApiKeyService apiKeyService;
    private final com.chatbot.core.tenant.mapper.TenantApiKeyMapper tenantApiKeyMapper;

    @GetMapping
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<TenantApiKeyResponse>>> listApiKeys() {
        return ResponseEntity.ok(ApiResponse.success(apiKeyService.listApiKeys().stream()
                .map(tenantApiKeyMapper::toResponse).toList()));
    }

    @PostMapping
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<TenantApiKeyCreatedResponse>> createApiKey(
            @Valid @RequestBody CreateTenantApiKeyRequest request) {
        return ResponseEntity.ok(ApiResponse.success(apiKeyService.createApiKey(
                request.name(), request.role(), request.expiresAt())));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<TenantApiKeyResponse>> revokeApiKey(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success(tenantApiKeyMapper.toResponse(apiKeyService.revokeApiKey(id))));
    }
}
