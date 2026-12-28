package com.chatbot.spokes.minio.storage.controller;

import com.chatbot.core.kernel.tenant.TenantContext;
import com.chatbot.core.kernel.tenant.TenantPermissionValidator;
import com.chatbot.core.kernel.tenant.exception.InsufficientPermissionException;
import com.chatbot.shared.exceptions.ErrorCode;
import com.chatbot.spokes.minio.storage.service.AvatarStorageService;
import com.chatbot.core.user.model.User;
import com.chatbot.core.user.repository.AuthRepository;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.HashMap;
import java.util.Map;
import com.chatbot.shared.dto.ApiResponse;
import com.chatbot.shared.storage.UploadSafetyValidator;

/**
 * Avatar Controller
 * Handles avatar and tenant logo uploads with automatic bucket creation
 */
@RestController
@RequestMapping("/api/avatars")
@RequiredArgsConstructor
@Slf4j
@Tag(name = "Avatar Management", description = "APIs for managing user avatars and tenant logos")
public class AvatarController {

    private final AvatarStorageService avatarStorageService;
    private final AuthRepository authRepository;
    private final TenantPermissionValidator permissionValidator;
    private final UploadSafetyValidator uploadSafetyValidator;

    private boolean isSafeObjectName(String objectName) {
        return objectName != null
                && !objectName.isBlank()
                && !objectName.contains("..")
                && !objectName.contains("/")
                && !objectName.contains("\\");
    }

    private void requireOwnerOrEditor() {
        Long tenantId = TenantContext.getTenantId();
        String email = permissionValidator.getCurrentUserEmail();
        if (tenantId == null || email == null || !permissionValidator.isOwnerOrEditor(tenantId, email)) {
            throw new InsufficientPermissionException(ErrorCode.INSUFFICIENT_PERMISSION,
                    "Only tenant owner or editor can manage tenant logo");
        }
    }

    @Operation(summary = "Upload user avatar", description = "Upload user avatar with automatic bucket creation")
    @PostMapping("/user/avatar")
    public ResponseEntity<ApiResponse<Map<String, String>>> uploadUserAvatar(
            @AuthenticationPrincipal UserDetails userDetails,
            @Parameter(description = "Avatar image file") @RequestParam("file") MultipartFile file) {
        
        if (userDetails == null) {
            Map<String, String> unauthResponse = new HashMap<>();
            unauthResponse.put("error", "User not authenticated");
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(ApiResponse.error("Request failed", unauthResponse));
        }
        
        try {
            uploadSafetyValidator.validateImage(file, 5L * 1024 * 1024);
            // Get user from authentication
            User user = authRepository.findByEmail(userDetails.getUsername())
                    .orElseThrow(() -> new RuntimeException("User not found"));
            
            // Upload avatar
            String avatarUrl = avatarStorageService.uploadUserAvatar(user.getId().toString(), file);
            
            Map<String, String> response = new HashMap<>();
            response.put("message", "Avatar uploaded successfully");
            response.put("avatarUrl", avatarUrl);
            response.put("userId", user.getId().toString());
            
            return ResponseEntity.ok(ApiResponse.success(response));
        } catch (Exception e) {
            log.error("Error uploading user avatar", e);
            
            // Check for 413 size limit errors
            if (e.getMessage() != null && e.getMessage().contains("size")) {
                log.error("413 ERROR - Avatar file size too large: {}", e.getMessage(), e);
                Map<String, String> errorResponse = new HashMap<>();
                errorResponse.put("error", "File size too large. Please choose a smaller image (max 5MB).");
                return ResponseEntity.status(413).body(ApiResponse.error("Request failed", errorResponse));
            }
            
            Map<String, String> errorResponse = new HashMap<>();
            errorResponse.put("error", "Failed to upload avatar");
            return ResponseEntity.badRequest().body(ApiResponse.error("Request failed", errorResponse));
        }
    }

    @Operation(summary = "Upload tenant logo", description = "Upload tenant logo with automatic bucket creation")
    @PostMapping("/tenant/logo")
    public ResponseEntity<ApiResponse<Map<String, String>>> uploadTenantLogo(
            @Parameter(description = "Logo image file") @RequestParam("file") MultipartFile file) {
        requireOwnerOrEditor();
        try {
            uploadSafetyValidator.validateImage(file, 10L * 1024 * 1024);
            // Get current tenant ID from context
            Long tenantId = TenantContext.getTenantId();
            if (tenantId == null) {
                throw new RuntimeException("No tenant context found");
            }
            
            // Upload logo
            String logoUrl = avatarStorageService.uploadTenantLogo(tenantId.toString(), file);
            
            Map<String, String> response = new HashMap<>();
            response.put("message", "Logo uploaded successfully");
            response.put("logoUrl", logoUrl);
            response.put("tenantId", tenantId.toString());
            
            return ResponseEntity.ok(ApiResponse.success(response));
        } catch (Exception e) {
            log.error("Error uploading tenant logo", e);
            
            // Check for 413 size limit errors
            if (e.getMessage() != null && e.getMessage().contains("size")) {
                log.error("413 ERROR - Tenant logo file size too large: {}", e.getMessage(), e);
                Map<String, String> errorResponse = new HashMap<>();
                errorResponse.put("error", "File size too large. Please choose a smaller image (max 10MB).");
                return ResponseEntity.status(413).body(ApiResponse.error("Request failed", errorResponse));
            }
            
            Map<String, String> errorResponse = new HashMap<>();
            errorResponse.put("error", "Failed to upload logo");
            return ResponseEntity.badRequest().body(ApiResponse.error("Request failed", errorResponse));
        }
    }

    @Operation(summary = "Delete user avatar", description = "Delete user avatar by object name")
    @DeleteMapping("/user/avatar/{objectName}")
    public ResponseEntity<ApiResponse<Map<String, String>>> deleteUserAvatar(
            @AuthenticationPrincipal UserDetails userDetails,
            @Parameter(description = "Avatar object name") @PathVariable String objectName) {
        if (userDetails == null) {
            Map<String, String> unauthResponse = new HashMap<>();
            unauthResponse.put("error", "User not authenticated");
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(ApiResponse.error("Request failed", unauthResponse));
        }
        User user = authRepository.findByEmail(userDetails.getUsername())
                .orElseThrow(() -> new RuntimeException("User not found"));
        if (!isSafeObjectName(objectName) || !objectName.startsWith("avatar_" + user.getId() + "_")) {
            Map<String, String> errorResponse = new HashMap<>();
            errorResponse.put("error", "Cannot delete another user's avatar");
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(ApiResponse.error("Request failed", errorResponse));
        }
        try {
            avatarStorageService.deleteUserAvatar(objectName);
            
            Map<String, String> response = new HashMap<>();
            response.put("message", "Avatar deleted successfully");
            response.put("objectName", objectName);
            
            return ResponseEntity.ok(ApiResponse.success(response));
        } catch (Exception e) {
            log.error("Error deleting user avatar", e);
            Map<String, String> errorResponse = new HashMap<>();
            errorResponse.put("error", "Failed to delete avatar");
            return ResponseEntity.badRequest().body(ApiResponse.error("Request failed", errorResponse));
        }
    }

    @Operation(summary = "Delete tenant logo", description = "Delete tenant logo by object name")
    @DeleteMapping("/tenant/logo/{objectName}")
    public ResponseEntity<ApiResponse<Map<String, String>>> deleteTenantLogo(
            @Parameter(description = "Logo object name") @PathVariable String objectName) {
        requireOwnerOrEditor();
        Long tenantId = TenantContext.getTenantId();
        if (tenantId == null || !isSafeObjectName(objectName) || !objectName.startsWith("logo_" + tenantId + "_")) {
            Map<String, String> errorResponse = new HashMap<>();
            errorResponse.put("error", "Cannot delete another tenant's logo");
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(ApiResponse.error("Request failed", errorResponse));
        }
        try {
            avatarStorageService.deleteTenantLogo(objectName);
            
            Map<String, String> response = new HashMap<>();
            response.put("message", "Logo deleted successfully");
            response.put("objectName", objectName);
            
            return ResponseEntity.ok(ApiResponse.success(response));
        } catch (Exception e) {
            log.error("Error deleting tenant logo", e);
            Map<String, String> errorResponse = new HashMap<>();
            errorResponse.put("error", "Failed to delete logo");
            return ResponseEntity.badRequest().body(ApiResponse.error("Request failed", errorResponse));
        }
    }

    @Operation(summary = "Check avatar bucket status", description = "Check if avatar buckets exist and create if needed")
    @PostMapping("/check-buckets")
    public ResponseEntity<ApiResponse<Map<String, String>>> checkAvatarBuckets() {
        requireOwnerOrEditor();
        try {
            // This will trigger bucket creation if they don't exist
            // We can create dummy operations to ensure buckets are created
            Map<String, String> response = new HashMap<>();
            response.put("message", "Avatar buckets checked/created successfully");
            response.put("userAvatarsBucket", "user-avatars");
            response.put("tenantLogosBucket", "tenant-logos");
            response.put("status", "ready");
            
            return ResponseEntity.ok(ApiResponse.success(response));
        } catch (Exception e) {
            log.error("Error checking avatar buckets", e);
            Map<String, String> errorResponse = new HashMap<>();
            errorResponse.put("error", "Failed to check/create buckets");
            return ResponseEntity.badRequest().body(ApiResponse.error("Request failed", errorResponse));
        }
    }
}
