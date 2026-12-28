package com.chatbot.core.user.controller;

import com.chatbot.core.user.dto.*;
import com.chatbot.core.user.service.UserService;
import com.chatbot.core.user.mapper.UserMapper;
import com.chatbot.core.user.model.User;
import com.chatbot.core.identity.security.CustomUserDetails;
import com.chatbot.core.kernel.tenant.TenantContext;
import com.chatbot.core.tenant.service.TenantPackageService;
import com.chatbot.core.kernel.tenant.TenantPermissionValidator;
import com.chatbot.core.kernel.tenant.exception.InsufficientPermissionException;
import com.chatbot.core.membership.repository.TenantMemberRepository;
import com.chatbot.core.membership.model.MembershipStatus;
import com.chatbot.shared.exceptions.ErrorCode;
import com.chatbot.core.payment.plan.model.Package;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import jakarta.validation.Valid;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
// import io.swagger.v3.oas.annotations.responses.ApiResponse; // Use fully qualified name to avoid conflict
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;
import java.util.Map;
import java.util.HashMap;

/**
 * User Controller - REST API cho Frontend
 */
@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
@Slf4j
@Tag(name = "User Management", description = "User profile and management operations")
public class UserController {

    private final UserService userService;
    private final UserMapper userMapper;
    private final TenantPackageService tenantPackageService;
    private final TenantPermissionValidator permissionValidator;
    private final TenantMemberRepository tenantMemberRepository;

    private void requireAdminOrTenantOwner() {
        String email = permissionValidator.getCurrentUserEmail();
        Long tenantId = TenantContext.getTenantId();
        boolean allowed = email != null && (
                permissionValidator.isAdmin(email)
                || (tenantId != null && permissionValidator.isTenantAdmin(tenantId, email)));
        if (!allowed) {
            throw new InsufficientPermissionException(ErrorCode.INSUFFICIENT_PERMISSION,
                    "Only admin or tenant owner can perform this action");
        }
    }

    private void requireSelfOrAdmin(Long targetUserId) {
        User current = permissionValidator.getCurrentUser();
        if (current == null) {
            throw new InsufficientPermissionException(
                    ErrorCode.USER_NOT_AUTHENTICATED, "User not authenticated");
        }
        if (current.getId().equals(targetUserId)) {
            return;
        }
        if (permissionValidator.isAdmin(current.getEmail())) {
            return;
        }
        Long tenantId = TenantContext.getTenantId();
        if (tenantId == null
                || !tenantMemberRepository.existsByTenantIdAndUserIdAndStatus(
                        tenantId, targetUserId, MembershipStatus.ACTIVE)) {
            throw new InsufficientPermissionException(
                    ErrorCode.CANNOT_ACCESS_TENANT,
                    "User is not a member of the current tenant");
        }
        if (!permissionValidator.isOwner(tenantId, current.getEmail())) {
            throw new InsufficientPermissionException(
                    ErrorCode.INSUFFICIENT_PERMISSION,
                    "Only tenant owner or system admin can access this user");
        }
    }

    // ===== NEW ENDPOINTS (/api/users) =====
    
    /**
     * Search all users with pagination
     */
    @GetMapping
    public ResponseEntity<com.chatbot.shared.dto.ApiResponse<org.springframework.data.domain.Page<UserSummaryResponse>>> searchUsers(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) com.chatbot.core.identity.model.SystemRole role,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        if (!permissionValidator.isAdmin(permissionValidator.getCurrentUserEmail())) {
            throw new InsufficientPermissionException(
                    ErrorCode.INSUFFICIENT_PERMISSION, "Only system admin can search users");
        }
        org.springframework.data.domain.Pageable pageable = org.springframework.data.domain.PageRequest.of(page, size, org.springframework.data.domain.Sort.by("id").descending());
        return ResponseEntity.ok(com.chatbot.shared.dto.ApiResponse.success(userService.searchUsers(search, role, pageable)));
    }

    /**
     * Update user active status
     */
    @PutMapping("/{id}/status")
    public ResponseEntity<Void> updateUserStatus(
            @PathVariable Long id,
            @RequestBody UpdateUserStatusRequest request) {
        if (!permissionValidator.isAdmin(permissionValidator.getCurrentUserEmail())) {
            throw new InsufficientPermissionException(
                    ErrorCode.INSUFFICIENT_PERMISSION, "Only system admin can update user status");
        }
        Boolean isActive = request.isActive();
        if (isActive != null) {
            userService.updateUserStatus(id, isActive);
        }
        return ResponseEntity.ok().build();
    }

    /**
     * Get current user profile
     */
    @GetMapping("/me")
    @Operation(
        summary = "Get current user profile",
        description = "Retrieve the complete profile information for the authenticated user.",
        responses = {
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Profile retrieved successfully",
                content = @Content(schema = @Schema(implementation = UserFullResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "Unauthorized")
        }
    )
    public ResponseEntity<com.chatbot.shared.dto.ApiResponse<UserFullResponse>> getMyProfile(
            @Parameter(hidden = true) @AuthenticationPrincipal CustomUserDetails currentUser) {
        if (currentUser == null || currentUser.getUser() == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        User user = currentUser.getUser();
        return ResponseEntity.ok(com.chatbot.shared.dto.ApiResponse.success(userService.getFullProfile(user.getId())));
    }

    /**
     * Get user profile by ID
     */
    @GetMapping("/{id}")
    public ResponseEntity<com.chatbot.shared.dto.ApiResponse<UserProfileResponse>> getUserProfile(@PathVariable Long id) {
        requireSelfOrAdmin(id);
        return ResponseEntity.ok(com.chatbot.shared.dto.ApiResponse.success(userService.getProfile(id)));
    }

    /**
     * Update current user profile
     */
    @PutMapping("/me")
    public ResponseEntity<com.chatbot.shared.dto.ApiResponse<UserProfileResponse>> updateMyProfile(
            @AuthenticationPrincipal CustomUserDetails currentUser,
            @Valid @RequestBody UserRequest request) {
        if (currentUser == null || currentUser.getUser() == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        User user = currentUser.getUser();
        UserProfileResponse response = userService.updateProfile(user.getId(), request);
        log.info("Updated profile for user: {}", currentUser.getUsername());
        return ResponseEntity.ok(com.chatbot.shared.dto.ApiResponse.success(response));
    }

    /**
     * Update user avatar
     */
    @PutMapping("/me/avatar")
    public ResponseEntity<com.chatbot.shared.dto.ApiResponse<UserProfileResponse>> updateAvatar(
            @AuthenticationPrincipal CustomUserDetails currentUser,
            @RequestParam("avatar") MultipartFile file) {
        if (currentUser == null || currentUser.getUser() == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        User user = currentUser.getUser();
        UserProfileResponse response = userService.updateAvatar(user.getId(), file);
        log.info("Updated avatar for user: {}", currentUser.getUsername());
        return ResponseEntity.ok(com.chatbot.shared.dto.ApiResponse.success(response));
    }

    /**
     * Get user basic info (for internal calls)
     */
    @GetMapping("/{id}/basic")
    public ResponseEntity<com.chatbot.shared.dto.ApiResponse<UserSummaryResponse>> getUserBasicInfo(@PathVariable Long id) {
        requireSelfOrAdmin(id);
        com.chatbot.core.user.model.User user = userService.getUser(id);
        
        UserSummaryResponse userDto = userMapper.toSummaryResponse(user);
        
        return ResponseEntity.ok(com.chatbot.shared.dto.ApiResponse.success(userDto));
    }

    // ===== LEGACY ENDPOINTS (/api/v1/user-info) - BACKWARD COMPATIBILITY =====
    
    /**
     * LEGACY: Get current user profile (backward compatibility)
     */
    @GetMapping("/v1/user-info/me")
    public ResponseEntity<com.chatbot.shared.dto.ApiResponse<UserFullResponse>> getMyProfileLegacy(
            @AuthenticationPrincipal CustomUserDetails currentUser) {
        if (currentUser == null || currentUser.getUser() == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        log.warn("Using legacy endpoint /api/v1/user-info/me - please migrate to /api/users/me");
        User user = currentUser.getUser();
        return ResponseEntity.ok(com.chatbot.shared.dto.ApiResponse.success(userService.getFullProfile(user.getId())));
    }

    /**
     * LEGACY: Update current user profile (backward compatibility)
     */
    @PutMapping("/v1/user-info/me")
    public ResponseEntity<com.chatbot.shared.dto.ApiResponse<UserProfileResponse>> updateMyProfileLegacy(
            @AuthenticationPrincipal CustomUserDetails currentUser,
            @Valid @RequestBody UserRequest request) {
        if (currentUser == null || currentUser.getUser() == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        log.warn("Using legacy endpoint /api/v1/user-info/me - please migrate to /api/users/me");
        User user = currentUser.getUser();
        UserProfileResponse response = userService.updateProfile(user.getId(), request);
        log.info("Updated profile for user: {}", currentUser.getUsername());
        return ResponseEntity.ok(com.chatbot.shared.dto.ApiResponse.success(response));
    }

    /**
     * LEGACY: Update user avatar (backward compatibility)
     */
    @PutMapping("/v1/user-info/me/avatar")
    public ResponseEntity<com.chatbot.shared.dto.ApiResponse<UserProfileResponse>> updateAvatarLegacy(
            @AuthenticationPrincipal CustomUserDetails currentUser,
            @RequestParam("avatar") MultipartFile file) {
        if (currentUser == null || currentUser.getUser() == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        log.warn("Using legacy endpoint /api/v1/user-info/me/avatar - please migrate to /api/users/me/avatar");
        User user = currentUser.getUser();
        UserProfileResponse response = userService.updateAvatar(user.getId(), file);
        log.info("Updated avatar for user: {}", currentUser.getUsername());
        return ResponseEntity.ok(com.chatbot.shared.dto.ApiResponse.success(response));
    }

    // ===== LEGACY ENDPOINTS FOR BASIC/PROFESSIONAL INFO =====
    
    /**
     * LEGACY: Update Basic Info Only (backward compatibility)
     */
    @PutMapping("/v1/user-info/me/basic-info")
    public ResponseEntity<com.chatbot.shared.dto.ApiResponse<UserProfileResponse>> updateBasicInfoLegacy(
            @AuthenticationPrincipal CustomUserDetails currentUser,
            @Valid @RequestBody UserRequest request) {
        if (currentUser == null || currentUser.getUser() == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        log.warn("Using legacy endpoint /api/v1/user-info/me/basic-info - please migrate to /api/users/me/basic-info");
        User user = currentUser.getUser();
        UserProfileResponse response = userService.updateBasicInfo(user.getId(), request);
        log.info("Updated basic info for user: {}", currentUser.getUsername());
        return ResponseEntity.ok(com.chatbot.shared.dto.ApiResponse.success(response));
    }

    /**
     * LEGACY: Update Professional Info Only (backward compatibility)
     */
    @PutMapping("/v1/user-info/me/professional-info")
    public ResponseEntity<com.chatbot.shared.dto.ApiResponse<UserProfileResponse>> updateProfessionalInfoLegacy(
            @AuthenticationPrincipal CustomUserDetails currentUser,
            @Valid @RequestBody UserRequest request) {
        if (currentUser == null || currentUser.getUser() == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        log.warn("Using legacy endpoint /api/v1/user-info/me/professional-info - please migrate to /api/users/me/professional-info");
        User user = currentUser.getUser();
        UserProfileResponse response = userService.updateProfessionalInfo(user.getId(), request);
        log.info("Updated professional info for user: {}", currentUser.getUsername());
        return ResponseEntity.ok(com.chatbot.shared.dto.ApiResponse.success(response));
    }

    // ===== NEW ENDPOINTS FOR BASIC/PROFESSIONAL INFO =====
    
    /**
     * Update Basic Info Only - Separate endpoint for basic information
     */
    @PutMapping("/me/basic-info")
    public ResponseEntity<com.chatbot.shared.dto.ApiResponse<UserProfileResponse>> updateBasicInfo(
            @AuthenticationPrincipal CustomUserDetails currentUser,
            @Valid @RequestBody UserRequest request) {
        if (currentUser == null || currentUser.getUser() == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        User user = currentUser.getUser();
        UserProfileResponse response = userService.updateBasicInfo(user.getId(), request);
        log.info("Updated basic info for user: {}", currentUser.getUsername());
        return ResponseEntity.ok(com.chatbot.shared.dto.ApiResponse.success(response));
    }

    /**
     * Cancel user's own join request
     */
    @DeleteMapping("/join-requests/{requestId}")
    public ResponseEntity<Void> cancelJoinRequest(
            @AuthenticationPrincipal CustomUserDetails currentUser,
            @PathVariable Long requestId
    ) {
        if (currentUser == null || currentUser.getUser() == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        User user = currentUser.getUser();
        userService.cancelJoinRequest(requestId, user);
        log.info("Cancelled join request: {} for user: {}", requestId, currentUser.getUsername());
        return ResponseEntity.noContent().build();
    }

    /**
     * Get current user's package information
     */
    @GetMapping("/current-package")
    @Operation(
        summary = "Get current user package",
        description = "Retrieve the current package information for the authenticated user."
    )
    public ResponseEntity<com.chatbot.shared.dto.ApiResponse<Map<String, Object>>> getCurrentPackage(
            @AuthenticationPrincipal CustomUserDetails currentUser) {
        if (currentUser == null || currentUser.getUser() == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        User user = currentUser.getUser();
        
        try {
            Long tenantId = TenantContext.getTenantId();
            if (tenantId == null && user != null && user.getEmail() != null) {
                try {
                    tenantId = tenantPackageService.extractTenantIdWithFallback(null, user.getEmail());
                } catch (Exception ex) {
                    log.warn("User {} has no tenant association: {}", user.getId(), ex.getMessage());
                }
            }
            
            if (tenantId == null) {
                log.warn("User {} has no tenant association", user != null ? user.getId() : "null");
                Map<String, Object> response = new HashMap<>();
                response.put("currentPackage", null);
                response.put("packageHistory", List.of());
                response.put("error", "No tenant association found");
                return ResponseEntity.ok(com.chatbot.shared.dto.ApiResponse.success(response));
            }
            
            // Get current package from TenantPackageService
            Package currentPackage = tenantPackageService.getCurrentTenantPackage(tenantId);
            
            // Package history list
            List<Map<String, Object>> packageHistory = List.of();
            
            Map<String, Object> currentPackageData = new HashMap<>();
            if (currentPackage != null) {
                currentPackageData.put("id", currentPackage.getPackageId());
                currentPackageData.put("name", currentPackage.getName());
                currentPackageData.put("price", currentPackage.getPrice());
                currentPackageData.put("duration", "Vĩnh viễn"); // Could be enhanced with actual duration logic
                currentPackageData.put("messageLimit", currentPackage.getMessageLimit());
                currentPackageData.put("chatbotLimit", currentPackage.getChatbotLimit());
                currentPackageData.put("hasPrioritySupport", currentPackage.getHasPrioritySupport());
                currentPackageData.put("hasAnalytics", currentPackage.getHasAnalytics());
                currentPackageData.put("hasAdvancedAnalytics", currentPackage.getHasAdvancedAnalytics());
                currentPackageData.put("hasCustomIntegrations", currentPackage.getHasCustomIntegrations());
                currentPackageData.put("hasDedicatedSupport", currentPackage.getHasDedicatedSupport());
                currentPackageData.put("hasCustomFeatures", currentPackage.getHasCustomFeatures());
                currentPackageData.put("hasSlaGuarantee", currentPackage.getHasSlaGuarantee());
            } else {
                currentPackageData.put("id", "free");
                currentPackageData.put("name", "Free");
                currentPackageData.put("price", 0);
                currentPackageData.put("duration", "Vĩnh viễn");
            }
            
            Map<String, Object> response = new HashMap<>();
            response.put("currentPackage", currentPackageData);
            response.put("packageHistory", packageHistory != null ? packageHistory : List.of());
            
            log.info("Retrieved package information for user: {}, tenant: {}", user.getId(), tenantId);
            
            return ResponseEntity.ok(com.chatbot.shared.dto.ApiResponse.success(response));
            
        } catch (Exception e) {
            log.error("Error retrieving package information for user {}: {}", user.getId(), e.getMessage(), e);
            
            // Return error response with fallback data
            Map<String, Object> response = new HashMap<>();
            response.put("currentPackage", Map.of(
                "id", "free",
                "name", "Free",
                "price", 0,
                "duration", "Vĩnh viễn"
            ));
            response.put("packageHistory", List.of());
            response.put("error", "Failed to load package info");
            
            return ResponseEntity.ok(com.chatbot.shared.dto.ApiResponse.success(response));
        }
    }
}
