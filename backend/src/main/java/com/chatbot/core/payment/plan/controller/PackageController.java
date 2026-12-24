package com.chatbot.core.payment.plan.controller;

import com.chatbot.core.payment.plan.dto.PackageRequest;
import com.chatbot.core.payment.plan.dto.PackageResponse;
import com.chatbot.core.payment.plan.model.Package;
import com.chatbot.core.payment.plan.service.PackageService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import jakarta.validation.Valid;
import com.chatbot.shared.dto.ApiResponse;

@RestController
@RequestMapping({"/api/payment/packages", "/api/v1/packages"})
@RequiredArgsConstructor
@Slf4j
@Tag(name = "Package Management", description = "Package management endpoints")
public class PackageController {

    private final PackageService packageService;
    private final com.chatbot.core.payment.plan.mapper.PackageMapper packageMapper;

    /**
     * Get all active packages
     */
    @GetMapping("/active")
    @Operation(
        summary = "Get active packages",
        description = "Get all active packages ordered by sort order"
    )
    public ResponseEntity<ApiResponse<List<PackageResponse>>> getActivePackages() {
        log.info("📦 Fetching active packages");
        
        List<Package> packages = packageService.getActivePackages();
        List<PackageResponse> responses = packages.stream()
                .map(packageMapper::toResponse)
                .toList();
        
        return ResponseEntity.ok(ApiResponse.success(responses));
    }

    /**
     * Get package by packageId
     */
    @GetMapping("/{packageId}")
    @Operation(
        summary = "Get package by ID",
        description = "Get a specific package by its package ID"
    )
    public ResponseEntity<ApiResponse<PackageResponse>> getPackage(@PathVariable String packageId) {
        log.info("📦 Fetching package: {}", packageId);
        
        return packageService.getActivePackageByPackageId(packageId)
                .map(packageMapper::toResponse)
                .map(dto -> ResponseEntity.ok(ApiResponse.success(dto)))
                .orElse(ResponseEntity.notFound().build());
    }

    /**
     * Get all packages (including inactive) - Admin only
     */
    @GetMapping("/all")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(
        summary = "Get all packages (Admin)",
        description = "Get all packages including inactive ones - Admin only"
    )
    public ResponseEntity<ApiResponse<List<PackageResponse>>> getAllPackages() {
        log.info("📦 Fetching all packages (Admin)");
        
        List<Package> packages = packageService.getAllPackages();
        List<PackageResponse> responses = packages.stream()
                .map(packageMapper::toResponse)
                .toList();
        
        return ResponseEntity.ok(ApiResponse.success(responses));
    }

    /**
     * Create new package - Admin only
     */
    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(
        summary = "Create package (Admin)",
        description = "Create a new package - Admin only"
    )
    public ResponseEntity<ApiResponse<PackageResponse>> createPackage(@Valid @RequestBody PackageRequest request) {
        log.info("📦 Creating new package: {}", request.packageId());
        
        try {
            Package created = packageService.createPackage(packageMapper.toEntity(request));
            return ResponseEntity.ok(ApiResponse.success(packageMapper.toResponse(created)));
        } catch (Exception e) {
            log.error("❌ Failed to create package: {}", e.getMessage());
            return ResponseEntity.badRequest().build();
        }
    }

    /**
     * Update package - Admin only
     */
    @PutMapping("/{packageId}")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(
        summary = "Update package (Admin)",
        description = "Update an existing package - Admin only"
    )
    public ResponseEntity<ApiResponse<PackageResponse>> updatePackage(
            @PathVariable String packageId,
            @Valid @RequestBody PackageRequest request) {
        log.info("📦 Updating package: {}", packageId);
        
        try {
            Package updated = packageService.updatePackage(packageId, packageMapper.toEntity(request));
            return ResponseEntity.ok(ApiResponse.success(packageMapper.toResponse(updated)));
        } catch (Exception e) {
            log.error("❌ Failed to update package: {}", e.getMessage());
            return ResponseEntity.badRequest().build();
        }
    }

    /**
     * Delete package - Admin only
     */
    @DeleteMapping("/{packageId}")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(
        summary = "Delete package (Admin)",
        description = "Delete a package - Admin only"
    )
    public ResponseEntity<ApiResponse<Map<String, String>>> deletePackage(@PathVariable String packageId) {
        log.info("🗑️ Deleting package: {}", packageId);
        
        try {
            packageService.deletePackage(packageId);
            return ResponseEntity.ok(ApiResponse.success(Map.of("message", "Package deleted successfully")));
        } catch (Exception e) {
            log.error("❌ Failed to delete package: {}", e.getMessage());
            return ResponseEntity.badRequest().build();
        }
    }

    /**
     * Clear package cache - Admin only
     */
    @PostMapping("/cache/clear")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(
        summary = "Clear package cache (Admin)",
        description = "Clear package cache - Admin only"
    )
    public ResponseEntity<ApiResponse<Map<String, String>>> clearCache() {
        log.info("🧹 Clearing package cache");
        
        packageService.clearCache();
        return ResponseEntity.ok(ApiResponse.success(Map.of("message", "Cache cleared successfully")));
    }

    /**
     * Initialize default packages - Admin only
     */
    @PostMapping("/initialize")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(
        summary = "Initialize default packages (Admin)",
        description = "Initialize default package plans if table is empty"
    )
    public ResponseEntity<ApiResponse<List<PackageResponse>>> initializeDefaultPackages() {
        log.info("📦 Initializing default packages");
        List<Package> packages = packageService.initializeDefaultPackages();
        List<PackageResponse> responses = packages.stream()
                .map(packageMapper::toResponse)
                .toList();
        return ResponseEntity.ok(ApiResponse.success(responses));
    }

    /**
     * Check if packages are initialized
     */
    @GetMapping("/check-initialized")
    @Operation(
        summary = "Check initialized",
        description = "Check if packages exist"
    )
    public ResponseEntity<ApiResponse<Map<String, Boolean>>> checkInitialized() {
        boolean initialized = packageService.checkInitialized();
        return ResponseEntity.ok(ApiResponse.success(Map.of("initialized", initialized)));
    }

    /**
     * Permanently delete package - Admin only
     */
    @DeleteMapping("/{packageId}/permanent")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(
        summary = "Permanently delete package (Admin)",
        description = "Permanently delete a package from database - Admin only"
    )
    public ResponseEntity<ApiResponse<Map<String, String>>> permanentlyDeletePackage(@PathVariable String packageId) {
        log.info("🗑️ Permanently deleting package: {}", packageId);
        try {
            packageService.permanentlyDeletePackage(packageId);
            return ResponseEntity.ok(ApiResponse.success(Map.of("message", "Package permanently deleted successfully")));
        } catch (Exception e) {
            log.error("❌ Failed to permanently delete package: {}", e.getMessage());
            return ResponseEntity.badRequest().build();
        }
    }

}
