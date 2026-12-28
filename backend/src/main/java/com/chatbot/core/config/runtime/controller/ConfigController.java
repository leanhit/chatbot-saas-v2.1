package com.chatbot.core.config.runtime.controller;

import com.chatbot.core.config.runtime.dto.ConfigRequest;
import com.chatbot.core.config.runtime.dto.ConfigResponse;
import com.chatbot.core.config.runtime.service.ConfigCacheService;
import com.chatbot.core.config.runtime.service.RuntimeConfigService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
// import io.swagger.v3.oas.annotations.responses.ApiResponse; // Use fully qualified name to avoid conflict
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import com.chatbot.core.kernel.tenant.TenantContext;
import com.chatbot.core.kernel.tenant.TenantPermissionValidator;
import com.chatbot.core.kernel.tenant.TenantAccessGuard;
import com.chatbot.core.kernel.tenant.exception.InsufficientPermissionException;
import com.chatbot.shared.exceptions.ErrorCode;

import java.util.List;

@RestController
@RequestMapping("/api/configs")
@RequiredArgsConstructor
@Slf4j
@Tag(name = "Configuration Management", description = "Runtime and environment configuration operations")
public class ConfigController {

    private final RuntimeConfigService runtimeConfigService;
    private final ConfigCacheService configCacheService;
    private final TenantPermissionValidator permissionValidator;
    private final TenantAccessGuard tenantAccessGuard;

    private void requireScopeAccess(Long tenantId, Long userId) {
        String email = permissionValidator.getCurrentUserEmail();
        boolean adminBreakGlass = tenantId != null
                && tenantAccessGuard.allowAdminBreakGlass(
                        tenantId, email, "RUNTIME_CONFIG_ACCESS");
        if (userId != null) {
            Long currentUserId = permissionValidator.getCurrentUser().getId();
            if (!currentUserId.equals(userId) && !adminBreakGlass) {
                throw new InsufficientPermissionException(
                        ErrorCode.CANNOT_ACCESS_TENANT, "Cannot access another user's configuration");
            }
        }
        if (tenantId != null && !adminBreakGlass) {
            if (!permissionValidator.isActiveMember(tenantId, email)) {
                throw new InsufficientPermissionException(
                        ErrorCode.CANNOT_ACCESS_TENANT, "Tenant configuration access denied");
            }
        }
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(
        summary = "Create configuration",
        description = "Create a new configuration entry",
        responses = {
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Configuration created successfully",
                content = @Content(schema = @Schema(implementation = ConfigResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Invalid configuration data"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Access denied - Admin role required")
        }
    )
    public ResponseEntity<com.chatbot.shared.dto.ApiResponse<ConfigResponse>> createConfig(@Valid @RequestBody ConfigRequest request) {
        String email = permissionValidator.getCurrentUserEmail();
        if (request.tenantId() != null
                && !tenantAccessGuard.allowAdminBreakGlass(
                        request.tenantId(), email, "RUNTIME_CONFIG_CREATE")) {
            throw new InsufficientPermissionException(
                    ErrorCode.CANNOT_ACCESS_TENANT, "Tenant configuration access denied");
        }
        log.info("Creating config: {} with scope: {}", request.configKey(), request.configScope());
        ConfigResponse response = runtimeConfigService.createConfig(request);
        return ResponseEntity.ok(com.chatbot.shared.dto.ApiResponse.success(response));
    }

    @GetMapping("/{configKey}")
    @PreAuthorize("hasRole('USER') or hasRole('ADMIN')")
    @Operation(
        summary = "Get configuration by key",
        description = "Retrieve a specific configuration by key with optional tenant/user scope",
        responses = {
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Configuration retrieved successfully",
                content = @Content(schema = @Schema(implementation = ConfigResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Access denied"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Configuration not found")
        }
    )
    public ResponseEntity<com.chatbot.shared.dto.ApiResponse<ConfigResponse>> getConfig(
            @PathVariable String configKey,
            @RequestParam(required = false) Long tenantId,
            @RequestParam(required = false) Long userId) {
        requireScopeAccess(tenantId, userId);
        ConfigResponse response = runtimeConfigService.getConfig(configKey, tenantId, userId);
        return ResponseEntity.ok(com.chatbot.shared.dto.ApiResponse.success(response));
    }

    @GetMapping
    @PreAuthorize("hasRole('USER') or hasRole('ADMIN')")
    @Operation(
        summary = "Get all configurations",
        description = "Retrieve all configurations with optional tenant/user filtering",
        responses = {
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Configurations retrieved successfully",
                content = @Content(schema = @Schema(implementation = List.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Access denied")
        }
    )
    public ResponseEntity<com.chatbot.shared.dto.ApiResponse<List<ConfigResponse>>> getAllConfigs(
            @RequestParam(required = false) Long tenantId,
            @RequestParam(required = false) Long userId) {
        requireScopeAccess(tenantId, userId);
        List<ConfigResponse> configs = runtimeConfigService.getAllConfigs(tenantId, userId);
        return ResponseEntity.ok(com.chatbot.shared.dto.ApiResponse.success(configs));
    }

    @GetMapping("/{configKey}/value")
    @PreAuthorize("hasRole('USER') or hasRole('ADMIN')")
    @Operation(
        summary = "Get configuration value",
        description = "Retrieve only the value of a specific configuration",
        responses = {
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Configuration value retrieved successfully",
                content = @Content(schema = @Schema(implementation = String.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Access denied"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Configuration not found")
        }
    )
    public ResponseEntity<com.chatbot.shared.dto.ApiResponse<String>> getConfigValue(
            @PathVariable String configKey,
            @RequestParam(required = false) Long tenantId,
            @RequestParam(required = false) Long userId) {
        requireScopeAccess(tenantId, userId);
        String value = configCacheService.getConfigValue(configKey, tenantId, userId);
        return ResponseEntity.ok(com.chatbot.shared.dto.ApiResponse.success(value));
    }

    @PutMapping("/{configId}")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(
        summary = "Update configuration",
        description = "Update an existing configuration entry",
        responses = {
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Configuration updated successfully",
                content = @Content(schema = @Schema(implementation = ConfigResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Invalid configuration data"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Access denied - Admin role required"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Configuration not found")
        }
    )
    public ResponseEntity<com.chatbot.shared.dto.ApiResponse<ConfigResponse>> updateConfig(
            @PathVariable Long configId,
            @Valid @RequestBody ConfigRequest request) {
        
        ConfigResponse existing = runtimeConfigService.getConfigById(configId);
        ConfigResponse response = runtimeConfigService.updateConfig(configId, request);
        configCacheService.invalidateConfig(
                existing.configKey(), existing.tenantId(), existing.userId());
        
        return ResponseEntity.ok(com.chatbot.shared.dto.ApiResponse.success(response));
    }

    @DeleteMapping("/{configId}")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(
        summary = "Delete configuration",
        description = "Delete a configuration entry (admin only)",
        responses = {
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Configuration deleted successfully"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Access denied - Admin role required"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Configuration not found")
        }
    )
    public ResponseEntity<Void> deleteConfig(@PathVariable Long configId) {
        ConfigResponse config = runtimeConfigService.getConfigById(configId);
        runtimeConfigService.deleteConfig(configId);
        
        // Invalidate cache
        configCacheService.invalidateConfig(config.configKey(), config.tenantId(), config.userId());
        
        return ResponseEntity.ok().build();
    }

    @PostMapping("/cache/invalidate/tenant/{tenantId}")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(
        summary = "Invalidate tenant cache",
        description = "Clear all cached configurations for a specific tenant",
        responses = {
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Tenant cache invalidated successfully"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Access denied - Admin role required")
        }
    )
    public ResponseEntity<Void> invalidateTenantCache(@PathVariable Long tenantId) {
        configCacheService.invalidateTenantConfigs(tenantId);
        return ResponseEntity.ok().build();
    }

    @PostMapping("/cache/invalidate/user/{userId}")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(
        summary = "Invalidate user cache",
        description = "Clear all cached configurations for a specific user",
        responses = {
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "User cache invalidated successfully"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Access denied - Admin role required")
        }
    )
    public ResponseEntity<Void> invalidateUserCache(@PathVariable Long userId) {
        configCacheService.invalidateUserConfigs(userId);
        return ResponseEntity.ok().build();
    }

    @PostMapping("/cache/warmup")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(
        summary = "Warmup configuration cache",
        description = "Preload frequently used configurations into cache",
        responses = {
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Cache warmup completed successfully"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Access denied - Admin role required")
        }
    )
    public ResponseEntity<Void> warmupCache(
            @RequestParam(required = false) Long tenantId,
            @RequestParam(required = false) Long userId) {
        
        configCacheService.warmupCache(tenantId, userId);
        return ResponseEntity.ok().build();
    }
}
