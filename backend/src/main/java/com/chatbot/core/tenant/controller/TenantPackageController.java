package com.chatbot.core.tenant.controller;

import com.chatbot.core.kernel.tenant.TenantPermissionValidator;
import com.chatbot.core.tenant.service.TenantPackageService;
import com.chatbot.core.kernel.tenant.TenantAccessGuard;
import com.chatbot.core.kernel.tenant.exception.InsufficientPermissionException;
import com.chatbot.core.payment.plan.model.Package;
import com.chatbot.core.payment.plan.dto.PackageResponse;
import com.chatbot.core.tenant.dto.TenantPackageInfo;
import com.chatbot.core.tenant.dto.TenantPackageDetailResponse;
import com.chatbot.core.kernel.tenant.TenantContext;
import com.chatbot.shared.constants.ApiConstants;
import com.chatbot.shared.dto.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import jakarta.servlet.http.HttpServletRequest;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping(ApiConstants.BASE_PATH + "/tenant-packages")
@RequiredArgsConstructor
@Slf4j
@Tag(name = "Tenant Package Management", description = "API for managing tenant packages")
public class TenantPackageController {

    private final TenantPackageService tenantPackageService;
    private final com.chatbot.core.kernel.tenant.TenantPermissionValidator permissionValidator;
    private final TenantAccessGuard tenantAccessGuard;
    private final com.chatbot.core.payment.plan.mapper.PackageMapper packageMapper;

    /**
     * Get current package info with expiration details
     */
    @GetMapping("/current/info")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "Get current tenant package info with expiration", description = "Get the current package with expiration details for the authenticated tenant")
    public ResponseEntity<ApiResponse<TenantPackageInfo>> getCurrentPackageInfo(
            @AuthenticationPrincipal UserDetails userDetails,
            HttpServletRequest httpRequest) {
        if (userDetails == null) {
            return ResponseEntity.status(org.springframework.http.HttpStatus.UNAUTHORIZED)
                    .body(ApiResponse.error("User not authenticated"));
        }
        try {
            Long tenantId = extractTenantId(userDetails, httpRequest);
            
            TenantPackageInfo packageInfo = tenantPackageService.getCurrentTenantPackageInfo(tenantId);
            
            return ResponseEntity.ok(ApiResponse.success(packageInfo, "Current package info retrieved successfully"));
        } catch (InsufficientPermissionException e) {
            return forbidden(e);
        } catch (Exception e) {
            log.error("Error getting current package info: {}", e.getMessage(), e);
            return ResponseEntity.badRequest().body(ApiResponse.error("Error getting current package info: "));
        }
    }

    /**
     * Get current package info with expiration details by tenant key
     */
    @GetMapping("/current/info/{tenantKey}")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "Get current tenant package info by key", description = "Get the current package with expiration details for a specific tenant by key")
    public ResponseEntity<ApiResponse<TenantPackageInfo>> getCurrentPackageInfoByKey(@PathVariable String tenantKey) {
        try {
            Long tenantId = tenantPackageService.extractTenantIdWithFallback(tenantKey, null);
            tenantAccessGuard.requireActiveMember(
                    tenantId, permissionValidator.getCurrentUserEmail(), "TENANT_PACKAGE_READ");
            TenantPackageInfo packageInfo = tenantPackageService.getCurrentTenantPackageInfoByKey(tenantKey);
            
            return ResponseEntity.ok(ApiResponse.success(packageInfo, "Current package info retrieved successfully"));
        } catch (InsufficientPermissionException e) {
            return forbidden(e);
        } catch (Exception e) {
            log.error("Error getting current package info for tenant {}: {}", tenantKey, e.getMessage(), e);
            return ResponseEntity.badRequest().body(ApiResponse.error("Error getting current package info: "));
        }
    }

    /**
     * Get current package for current tenant
     */
    @GetMapping("/current")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "Get current tenant package", description = "Get the current package for the authenticated tenant")
    public ResponseEntity<ApiResponse<PackageResponse>> getCurrentPackage(
            @AuthenticationPrincipal UserDetails userDetails,
            HttpServletRequest httpRequest) {
        if (userDetails == null) {
            return ResponseEntity.status(org.springframework.http.HttpStatus.UNAUTHORIZED)
                    .body(ApiResponse.error("User not authenticated"));
        }
        try {
            Long tenantId = extractTenantId(userDetails, httpRequest);
            
            Package currentPackage = tenantPackageService.getCurrentTenantPackage(tenantId);
            
            if (currentPackage == null) {
                return ResponseEntity.ok(ApiResponse.success(null, "No package assigned"));
            }
            
            PackageResponse packageResponse = packageMapper.toResponse(currentPackage);
            return ResponseEntity.ok(ApiResponse.success(packageResponse, "Current package retrieved successfully"));
        } catch (InsufficientPermissionException e) {
            return forbidden(e);
        } catch (Exception e) {
            log.error("❌ Error getting current package: {}", e.getMessage(), e);
            return ResponseEntity.badRequest().body(ApiResponse.error("Error getting current package: "));
        }
    }

    /**
     * Get current package by tenant key
     */
    @GetMapping("/current/{tenantKey}")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "Get current tenant package by key", description = "Get the current package for a specific tenant by key")
    public ResponseEntity<ApiResponse<PackageResponse>> getCurrentPackageByKey(@PathVariable String tenantKey) {
        try {
            Long tenantId = tenantPackageService.extractTenantIdWithFallback(tenantKey, null);
            tenantAccessGuard.requireActiveMember(
                    tenantId, permissionValidator.getCurrentUserEmail(), "TENANT_PACKAGE_READ");
            Package currentPackage = tenantPackageService.getCurrentTenantPackageByKey(tenantKey);
            
            if (currentPackage == null) {
                return ResponseEntity.ok(ApiResponse.success(null, "No package assigned"));
            }
            
            PackageResponse packageResponse = packageMapper.toResponse(currentPackage);
            return ResponseEntity.ok(ApiResponse.success(packageResponse, "Current package retrieved successfully"));
        } catch (InsufficientPermissionException e) {
            return forbidden(e);
        } catch (Exception e) {
            log.error("❌ Error getting current package for tenant {}: {}", tenantKey, e.getMessage(), e);
            return ResponseEntity.badRequest().body(ApiResponse.error("Error getting current package: "));
        }
    }

    /**
     * Upgrade tenant package (admin only)
     */
    @PostMapping("/upgrade/{tenantId}")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Upgrade tenant package", description = "Upgrade a tenant to a specific package (Admin only)")
    public ResponseEntity<ApiResponse<String>> upgradeTenantPackage(
            @PathVariable Long tenantId,
            @RequestParam String packageId) {
        try {
            tenantPackageService.upgradeTenantPackage(tenantId, packageId);
            return ResponseEntity.ok(ApiResponse.success("Package upgraded successfully", "Tenant package upgraded to " + packageId));
        } catch (Exception e) {
            log.error("❌ Error upgrading package for tenant {}: {}", tenantId, e.getMessage(), e);
            return ResponseEntity.badRequest().body(ApiResponse.error("Error upgrading package: "));
        }
    }

    /**
     * Check if tenant has specific package
     */
    @GetMapping("/has-package/{tenantId}/{packageId}")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "Check tenant package", description = "Check if a tenant has a specific package")
    public ResponseEntity<ApiResponse<Boolean>> hasTenantPackage(
            @PathVariable Long tenantId,
            @PathVariable String packageId) {
        try {
            tenantAccessGuard.requireActiveMember(
                    tenantId, permissionValidator.getCurrentUserEmail(), "TENANT_PACKAGE_READ");
            boolean hasPackage = tenantPackageService.hasTenantPackage(tenantId, packageId);
            return ResponseEntity.ok(ApiResponse.success(hasPackage, "Package check completed"));
        } catch (InsufficientPermissionException e) {
            return forbidden(e);
        } catch (Exception e) {
            log.error("❌ Error checking package for tenant {}: {}", tenantId, e.getMessage(), e);
            return ResponseEntity.badRequest().body(ApiResponse.error("Error checking package: "));
        }
    }

    /**
     * Initialize existing tenants with free package (admin only)
     */
    @PostMapping("/initialize-existing")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Initialize existing tenants", description = "Assign free package to all existing tenants without packages (Admin only)")
    public ResponseEntity<ApiResponse<String>> initializeExistingTenants() {
        try {
            tenantPackageService.initializeExistingTenants();
            return ResponseEntity.ok(ApiResponse.success("Initialization completed", "Existing tenants initialized with free package"));
        } catch (Exception e) {
            log.error("Error initializing existing tenants: {}", e.getMessage(), e);
            return ResponseEntity.badRequest().body(ApiResponse.error("Error initializing tenants: "));
        }
    }

    /**
     * Get current package info without caching issues
     */
    @GetMapping("/my-package")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "Get my package info", description = "Get current user's package info")
    public ResponseEntity<ApiResponse<TenantPackageDetailResponse>> getMyPackage(
            @AuthenticationPrincipal UserDetails userDetails,
            HttpServletRequest httpRequest) {
        if (userDetails == null) {
            return ResponseEntity.status(org.springframework.http.HttpStatus.UNAUTHORIZED)
                    .body(ApiResponse.error("User not authenticated"));
        }
        try {
            Long tenantId = extractTenantId(userDetails, httpRequest);
            
            TenantPackageDetailResponse response = tenantPackageService.getMyPackageInfo(tenantId);
            
            return ResponseEntity.ok(ApiResponse.success(response, "Package info retrieved successfully"));
        } catch (InsufficientPermissionException e) {
            return forbidden(e);
        } catch (Exception e) {
            log.error("Error getting package info: {}", e.getMessage(), e);
            return ResponseEntity.badRequest().body(ApiResponse.error("Error getting package info: "));
        }
    }



    // Helper methods
    private Long extractTenantId(UserDetails userDetails, HttpServletRequest httpRequest) {
        // Extract from TenantContext (set by TenantContextInterceptor)
        Long tenantId = TenantContext.getTenantId();
        if (tenantId != null) {
            log.debug("Found tenant ID from context: {}", tenantId);
            tenantAccessGuard.requireActiveMember(
                    tenantId, permissionValidator.getCurrentUserEmail(), "TENANT_PACKAGE_READ");
            return tenantId;
        }
        
        String tenantKey = httpRequest.getHeader("X-Tenant-Key");
        String username = userDetails != null ? userDetails.getUsername() : null;
        
        tenantId = tenantPackageService.extractTenantIdWithFallback(tenantKey, username);
        tenantAccessGuard.requireActiveMember(
                tenantId, permissionValidator.getCurrentUserEmail(), "TENANT_PACKAGE_READ");
        return tenantId;
    }

    private <T> ResponseEntity<ApiResponse<T>> forbidden(InsufficientPermissionException exception) {
        return ResponseEntity.status(org.springframework.http.HttpStatus.FORBIDDEN)
                .body(ApiResponse.error(exception.getMessage()));
    }
}
