package com.chatbot.core.tenant.service;

import com.chatbot.core.kernel.tenant.exception.InsufficientPermissionException;
import com.chatbot.core.tenant.guard.TenantPermissionValidator;
import com.chatbot.core.address.model.OwnerType;
import com.chatbot.core.address.service.AddressService;
import com.chatbot.shared.exceptions.ResourceNotFoundException;
import com.chatbot.core.tenant.exception.*;

import com.chatbot.core.user.model.User;
import com.chatbot.core.user.repository.UserRepository;
import com.chatbot.core.tenant.dto.*;
import com.chatbot.core.tenant.mapper.TenantMapper;
import com.chatbot.core.tenant.model.*;
import com.chatbot.core.tenant.repository.TenantRepository;
import com.chatbot.core.tenant.guard.TenantAccessGuard;
import com.chatbot.core.tenant.port.TenantMembershipDataPort;
import com.chatbot.core.tenant.profile.model.TenantProfile;
import com.chatbot.core.tenant.profile.dto.TenantProfileResponse;
import com.chatbot.core.tenant.profile.repository.TenantProfileRepository;
import com.chatbot.core.user.repository.AuthRepository;
import com.chatbot.core.tenant.profile.service.TenantProfileService;

import com.chatbot.core.address.dto.AddressDetailResponse;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Caching;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;
import java.util.Map;
import java.util.Collections;
import java.util.Objects;
import java.util.stream.Collectors;
import com.chatbot.shared.utils.DateUtils;

@Service
@RequiredArgsConstructor
@Slf4j
public class TenantService {

    private final TenantRepository tenantRepository;
    private final AuthRepository authRepository;
    private final UserRepository userRepository;
    private final TenantMembershipDataPort tenantMembershipDataPort;
    private final TenantPackageService tenantPackageService;
    private final TenantProfileRepository tenantProfileRepository;
    private final TenantProfileService tenantProfileService;
    private final AddressService addressService;
    private final TenantAuditLogService auditLogService;
    private final TenantPermissionValidator permissionValidator;
    private final TenantAccessGuard tenantAccessGuard;
    private final TenantValidationService tenantValidationService;
    private final TenantMapper tenantMapper;
    @Qualifier("tenantTransactionManager")
    private final PlatformTransactionManager tenantTransactionManager;
    private final com.chatbot.core.tenant.mapper.TenantDetailMapper tenantDetailMapper;

    @Value("${tenant.trial.days:30}")
    private int trialDays;

    // =========================================================================
    // HELPERS
    // =========================================================================

    // =========================================================================
    // CREATE
    // =========================================================================

    public TenantResponse createTenant(CreateTenantRequest request) {
        log.info("[TenantService] Starting tenant creation");

        String currentUserEmail = permissionValidator.getCurrentUserEmail();
        log.info("[TenantService] Current user email: {}", currentUserEmail);

        // 1. Fetch User from User Hub DB BEFORE entering Tenant DB transaction
        User currentUser = getCurrentUser(currentUserEmail);
        log.info("[TenantService] Found user id: {}", currentUser.getId());

        // 2. Execute Tenant Hub DB creation strictly within tenantTransactionManager
        TransactionTemplate txTemplate = new TransactionTemplate(tenantTransactionManager);
        Tenant savedTenant = txTemplate.execute(status -> {
            Tenant tenant = createAndSaveTenant(request);
            createOwnerMembership(tenant, currentUser.getId());
            logAuditAction(tenant.getId(), currentUserEmail, tenant.getTenantKey());
            tenantPackageService.assignDefaultPackageToTenant(tenant);
            String fullName = currentUser.getProfile() != null
                    ? currentUser.getProfile().getFullName()
                    : currentUser.getEmail();
            String avatar = currentUser.getProfile() != null
                    ? currentUser.getProfile().getAvatar()
                    : null;
            tenantMembershipDataPort.publishOwnerActivated(
                    tenant.getId(), currentUser.getId(), currentUser.getEmail(), fullName, avatar);
            return tenant;
        });

        // Create the address after the tenant transaction commits.
        try {
            addressService.getOrCreateSingleAddress(savedTenant.getId(), OwnerType.TENANT, savedTenant.getId());
            log.info("[TenantService] Created empty address for tenant: {}", savedTenant.getId());
        } catch (Exception e) {
            log.error("[TenantService] Failed to create address for tenant {}: {}", savedTenant.getId(), e.getMessage(), e);
        }

        log.info("[TenantService] Tenant creation complete: key={}", savedTenant.getTenantKey());
        return tenantMapper.toResponse(savedTenant);
    }

    @Transactional(readOnly = true, transactionManager = "userTransactionManager", propagation = org.springframework.transaction.annotation.Propagation.REQUIRES_NEW)
    public User getCurrentUser(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + email));
    }

    private Tenant createAndSaveTenant(CreateTenantRequest request) {
        Tenant tenant = tenantMapper.toEntity(request, trialDays);
        Tenant savedTenant = tenantRepository.save(tenant);
        log.info("[TenantService] Tenant saved: id={}, key={}", savedTenant.getId(), savedTenant.getTenantKey());
        return savedTenant;
    }

    private void createOwnerMembership(Tenant tenant, Long userId) {
        tenantMembershipDataPort.createOwnerMembership(tenant.getId(), userId);
        log.info("[TenantService] Skipping profile creation for tenant: {}", tenant.getId());
    }

    private void logAuditAction(Long tenantId, String userEmail, String tenantKey) {
        auditLogService.logAction(tenantId, userEmail, "CREATE_TENANT",
                "Tenant created with key " + tenantKey);
    }

    // =========================================================================
    // READ
    // =========================================================================

    @Cacheable(value = "tenants", key = "#tenantId", unless = "#result == null")
    @Transactional(readOnly = true, transactionManager = "tenantTransactionManager")
    public Tenant getTenant(Long tenantId) {
        return tenantRepository.findById(tenantId)
                .orElseThrow(() -> new TenantNotFoundException("Tenant not found with ID: " + tenantId));
    }

    @Cacheable(value = "tenant-key-to-id", key = "#tenantKey", unless = "#result == null")
    @Transactional(readOnly = true, transactionManager = "tenantTransactionManager")
    public Long getTenantIdByKey(String tenantKey) {
        return tenantRepository.findByTenantKey(tenantKey)
                .map(Tenant::getId)
                .orElse(null);
    }

    /**
     * Get tenant ID and status by tenant key (cached).
     * Used by TenantContextInterceptor to avoid bypassing cache.
     */
    @Cacheable(value = "tenant-key-info", key = "#tenantKey", unless = "#result == null")
    @Transactional(readOnly = true, transactionManager = "tenantTransactionManager")
    public TenantKeyInfo getTenantInfoByKey(String tenantKey) {
        if (tenantKey == null || tenantKey.isBlank()) {
            return null;
        }
        var found = tenantRepository.findByTenantKey(tenantKey);
        if (found.isPresent()) {
            Tenant tenant = found.get();
            return new TenantKeyInfo(tenant.getId(), tenant.getStatus());
        }
        return null;
    }

    /**
     * DTO for tenant key resolution (ID + status).
     */
    @lombok.Data
    @lombok.NoArgsConstructor
    @lombok.AllArgsConstructor
    public static class TenantKeyInfo implements java.io.Serializable {
        private static final long serialVersionUID = 1L;
        private Long id;
        private TenantStatus status;

        public Long id() { return id; }
        public TenantStatus status() { return status; }
    }

    @Transactional(readOnly = true, transactionManager = "tenantTransactionManager")
    public TenantResponse getTenantForCurrentUser(Long tenantId) {
        String currentUserEmail = permissionValidator.getCurrentUserEmail();
        Long userId = authRepository.findByEmail(currentUserEmail)
                .map(User::getId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        if (!tenantMembershipDataPort.isActiveMember(tenantId, userId)) {
            throw new InsufficientPermissionException("Bạn không có quyền truy cập tenant này");
        }
        Tenant tenant = tenantRepository.findById(tenantId)
                .orElseThrow(() -> new TenantNotFoundException("Tenant not found with ID: " + tenantId));
        return tenantMapper.toResponse(tenant);
    }

    @Transactional(readOnly = true, transactionManager = "tenantTransactionManager")
    public TenantDetailResponse getTenantDetail(Long tenantId) {
        TenantResponse tenantResponse = getTenantForCurrentUser(tenantId);
        TenantProfileResponse profile = tenantProfileService.getProfile(tenantId);

        AddressDetailResponse addressDetail = null;
        try {
            addressDetail = addressService.getSingleAddressByOwner(tenantId, OwnerType.TENANT, tenantId);
        } catch (RuntimeException e) {
            log.debug("ℹ️ Address not found for tenant ID: {}", tenantId);
        }

        return tenantDetailMapper.toResponse(tenantResponse, profile, addressDetail);
    }

    /**
     * Lấy chi tiết tenant theo tenantKey.
     * PUBLIC tenant: bất kỳ user đã đăng nhập đều xem được.
     * PRIVATE tenant: chỉ member mới xem được.
     * NOTE: No @Transactional because this method uses cross-datasource operations (tenant, user, shared)
     */
    public TenantDetailResponse getTenantDetailByTenantKey(String tenantKey) {
        Tenant tenant = tenantRepository.findByTenantKey(tenantKey)
                .orElseThrow(() -> new TenantNotFoundException("Tenant not found with key: " + tenantKey));

        log.info("📝 [DEBUG] getTenantDetailByTenantKey - tenantKey: {}, tenantId: {}, currentPackageId: {}",
                tenantKey, tenant.getId(), tenant.getCurrentPackageId());

        // Kiểm tra quyền truy cập cho PRIVATE tenant
        tenantValidationService.validatePrivateTenantAccess(tenant);

        TenantResponse tenantResponse = tenantMapper.toResponse(tenant);
        
        TenantProfileResponse profile = null;
        try {
            profile = tenantProfileService.getProfile(tenant.getId());
        } catch (ResponseStatusException e) {
            // Tenant chưa có profile — bỏ qua
            log.info("[TenantService] Profile not found for tenant {}, treating as null", tenant.getId());
        } catch (Exception e) {
            log.error("[TenantService] Unexpected error getting profile for tenant {}: {}", tenant.getId(), e.getMessage(), e);
            throw e;
        }

        AddressDetailResponse addressDetail = null;
        try {
            addressDetail = addressService.getSingleAddressByOwner(tenant.getId(), OwnerType.TENANT, tenant.getId());
        } catch (RuntimeException e) {
            // Tenant chưa có địa chỉ — bỏ qua
            log.info("[TenantService] Address not found for tenant {}, treating as null", tenant.getId());
        }

        return tenantDetailMapper.toResponse(tenantResponse, profile, addressDetail);
    }

    @Transactional(readOnly = true, transactionManager = "tenantTransactionManager")
    public List<TenantDetailResponse> getUserTenantsDetail() {
        String currentUserEmail = permissionValidator.getCurrentUserEmail();
        Long userId = authRepository.findByEmail(currentUserEmail)
                .map(User::getId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        List<Long> tenantIds = tenantMembershipDataPort.findTenantIdsByUserId(userId);

        if (tenantIds.isEmpty()) return Collections.emptyList();

        Map<Long, Tenant> tenantsById = tenantRepository.findAllById(tenantIds).stream()
                .collect(java.util.stream.Collectors.toMap(Tenant::getId, tenant -> tenant));
        List<Tenant> tenants = tenantIds.stream()
                .map(tenantsById::get)
                .filter(Objects::nonNull)
                .collect(java.util.stream.Collectors.toList());
        Map<Long, TenantProfileResponse> profiles = tenantProfileService.getProfilesByTenantIds(tenantIds);

        return tenants.stream().map(tenant -> tenantDetailMapper.toResponse(
                tenantMapper.toResponse(tenant),
                profiles.get(tenant.getId()),
                Collections.emptyList()
        )).collect(Collectors.toList());
    }

    @Transactional(readOnly = true, transactionManager = "tenantTransactionManager")
    public Page<TenantSearchResponse> searchTenants(TenantSearchRequest request, String currentUserEmail) {
        // Use optimized query with FETCH JOIN to avoid N+1 problem
        Page<Tenant> tenantsPage = tenantRepository.findByVisibilityAndStatusAndNameContainingIgnoreCaseWithProfile(
                TenantVisibility.PUBLIC,
                TenantStatus.ACTIVE,
                request.keyword() != null ? request.keyword() : "",
                request.toPageable()
        );

        Long userId = authRepository.findByEmail(currentUserEmail)
                .map(User::getId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        
        List<Long> tenantIds = tenantsPage.getContent().stream()
                .map(Tenant::getId).collect(Collectors.toList());
        Map<Long, AddressDetailResponse> addressesByTenant =
                addressService.getAddressesByTenantIds(tenantIds);
        
        // Fix N+1 query: fetch only memberships for the tenants in the current page
        Map<Long, TenantMembershipStatus> membershipStatuses =
                tenantMembershipDataPort.findStatusesByUserIdAndTenantIds(userId, tenantIds);

        // Profiles are already fetched via FETCH JOIN, no need for separate query
        Map<Long, com.chatbot.core.tenant.profile.dto.TenantProfileResponse> profilesMap = new java.util.HashMap<>();
        for (Tenant tenant : tenantsPage.getContent()) {
            if (tenant.getProfile() != null) {
                com.chatbot.core.tenant.profile.model.TenantProfile profile = tenant.getProfile();
                profilesMap.put(tenant.getId(), com.chatbot.core.tenant.profile.dto.TenantProfileResponse.builder()
                        .tenantId(profile.getId())
                        .description(profile.getDescription())
                        .industry(profile.getIndustry())
                        .plan(profile.getPlan())
                        .companySize(profile.getCompanySize())
                        .legalName(profile.getLegalName())
                        .taxCode(profile.getTaxCode())
                        .contactEmail(profile.getContactEmail())
                        .contactPhone(profile.getContactPhone())
                        .website(profile.getWebsite())
                        .logoUrl(profile.getLogoUrl())
                        .faviconUrl(profile.getFaviconUrl())
                        .primaryColor(profile.getPrimaryColor())
                        .build());
            }
        }

        return tenantsPage.map(tenant -> {
            TenantMembershipStatus status =
                    membershipStatuses.getOrDefault(tenant.getId(), TenantMembershipStatus.NONE);

            com.chatbot.core.tenant.profile.dto.TenantProfileResponse profile = profilesMap.get(tenant.getId());

            String province = "";
            AddressDetailResponse address = addressesByTenant.get(tenant.getId());
            if (address != null && address.province() != null) {
                province = address.province();
            }

            return TenantSearchResponse.builder()
                    .id(tenant.getId())
                    .tenantKey(tenant.getTenantKey())
                    .name(tenant.getName())
                    .status(tenant.getStatus())
                    .visibility(tenant.getVisibility())
                    .createdAt(DateUtils.toInstant(tenant.getCreatedAt()))
                    .membershipStatus(status)
                    .logoUrl(profile != null ? profile.logoUrl() : null)
                    .contactEmail(profile != null ? profile.contactEmail() : null)
                    .province(province)
                    .build();
        });
    }

    // =========================================================================
    // STATUS TRANSITIONS
    // =========================================================================

    @Caching(evict = {
        @CacheEvict(value = "tenants", key = "#tenantId")
    })
    @Transactional(transactionManager = "tenantTransactionManager")
    public void suspendTenant(Long tenantId) {
        suspendTenantInternal(tenantId, permissionValidator.getCurrentUserEmail(), false);
    }

    @Caching(evict = {
        @CacheEvict(value = "tenants", key = "#tenantId")
    })
    @Transactional(transactionManager = "tenantTransactionManager")
    public void suspendTenantAsInternal(Long tenantId) {
        suspendTenantInternal(tenantId, "internal-service", true);
    }

    private void suspendTenantInternal(
            Long tenantId, String currentUserEmail, boolean internalService) {
        Tenant tenant = getTenant(tenantId);

        if (!internalService && !permissionValidator.isAdmin(currentUserEmail)) {
            throw new InsufficientPermissionException(com.chatbot.shared.exceptions.ErrorCode.CANNOT_SUSPEND_TENANT, "Only admin can suspend tenant");
        }

        tenantValidationService.validateStatusTransition(tenant.getStatus(), TenantStatus.SUSPENDED);
        tenant.setStatus(TenantStatus.SUSPENDED);
        tenant.setUpdatedAt(DateUtils.nowUtcLocalDateTime());
        tenantRepository.save(tenant);

        auditLogService.logAction(tenantId, currentUserEmail, "SUSPEND_TENANT", "Tenant suspended");
        log.info("[TenantService] Tenant {} suspended by {}", tenantId, currentUserEmail);
    }

    @Caching(evict = {
        @CacheEvict(value = "tenants", key = "#tenantId")
    })
    @Transactional(transactionManager = "tenantTransactionManager")
    public void activateTenant(Long tenantId) {
        activateTenantInternal(tenantId, permissionValidator.getCurrentUserEmail(), false);
    }

    @Caching(evict = {
        @CacheEvict(value = "tenants", key = "#tenantId")
    })
    @Transactional(transactionManager = "tenantTransactionManager")
    public void activateTenantAsInternal(Long tenantId) {
        activateTenantInternal(tenantId, "internal-service", true);
    }

    private void activateTenantInternal(
            Long tenantId, String currentUserEmail, boolean internalService) {
        Tenant tenant = getTenant(tenantId);

        if (!internalService && !permissionValidator.isAdmin(currentUserEmail)) {
            throw new InsufficientPermissionException(com.chatbot.shared.exceptions.ErrorCode.CANNOT_RESUME_TENANT, "Only admin can activate tenant");
        }

        tenantValidationService.validateStatusTransition(tenant.getStatus(), TenantStatus.ACTIVE);
        tenant.setStatus(TenantStatus.ACTIVE);
        tenant.setUpdatedAt(DateUtils.nowUtcLocalDateTime());
        tenantRepository.save(tenant);

        auditLogService.logAction(tenantId, currentUserEmail, "ACTIVATE_TENANT", "Tenant activated");
        log.info("[TenantService] Tenant {} activated by {}", tenantId, currentUserEmail);
    }

    @Caching(evict = {
        @CacheEvict(value = "tenants", key = "#tenantId")
    })
    @Transactional(transactionManager = "tenantTransactionManager")
    public void deactivateTenant(Long tenantId) {
        Tenant tenant = getTenant(tenantId);
        String currentUserEmail = permissionValidator.getCurrentUserEmail();

        if (!permissionValidator.isOwner(tenantId, currentUserEmail)) {
            throw new InsufficientPermissionException(com.chatbot.shared.exceptions.ErrorCode.CANNOT_DELETE_TENANT, "Only owner can deactivate tenant");
        }

        tenantValidationService.validateStatusTransition(tenant.getStatus(), TenantStatus.INACTIVE);
        tenant.setStatus(TenantStatus.INACTIVE);
        tenant.setUpdatedAt(DateUtils.nowUtcLocalDateTime());
        tenantRepository.save(tenant);

        auditLogService.logAction(tenantId, currentUserEmail, "DEACTIVATE_TENANT", "Tenant deactivated");
        log.info("[TenantService] Tenant {} deactivated by {}", tenantId, currentUserEmail);
    }

    /**
     * Soft-delete tenant — chỉ ADMIN hoặc OWNER.
     */
    @Caching(evict = {
        @CacheEvict(value = "tenants", key = "#tenantId")
    })
    @Transactional(value = "tenantTransactionManager", rollbackFor = Exception.class)
    public void deleteTenant(Long tenantId) {
        deleteTenantInternal(tenantId, permissionValidator.getCurrentUserEmail(), false);
    }

    @Caching(evict = {
        @CacheEvict(value = "tenants", key = "#tenantId")
    })
    @Transactional(value = "tenantTransactionManager", rollbackFor = Exception.class)
    public void deleteTenantAsInternal(Long tenantId) {
        deleteTenantInternal(tenantId, "internal-service", true);
    }

    private void deleteTenantInternal(
            Long tenantId, String currentUserEmail, boolean internalService) {
        Tenant tenant = tenantRepository.findById(tenantId)
                .orElseThrow(() -> new TenantNotFoundException("Tenant not found with ID: " + tenantId));

        // Defense-in-depth: kiểm tra quyền ngay tại tầng service
        if (!internalService
                && !tenantAccessGuard.allowOwnerOrAdminBreakGlass(
                        tenantId, currentUserEmail, "TENANT_DELETE")) {
            throw new InsufficientPermissionException(com.chatbot.shared.exceptions.ErrorCode.CANNOT_DELETE_TENANT, "Only ADMIN or OWNER can delete tenant");
        }

        tenant.setStatus(TenantStatus.DELETED);
        tenant.softDelete();
        tenantRepository.save(tenant);

        auditLogService.logAction(tenantId, currentUserEmail, "DELETE_TENANT", "Tenant soft-deleted");
        log.info("[TenantService] Tenant {} soft-deleted by {}", tenantId, currentUserEmail);

    }

    // =========================================================================
    // SWITCH
    // =========================================================================

    @Transactional(readOnly = true, transactionManager = "tenantTransactionManager")
    public TenantResponse switchTenant(Long tenantId) {
        return getTenantForCurrentUser(tenantId);
    }

    @Transactional(value = "tenantTransactionManager", readOnly = true, rollbackFor = Exception.class)
    public TenantResponse switchTenantByKey(String tenantKey) {
        Tenant tenant = tenantRepository.findByTenantKey(tenantKey)
                .orElseThrow(() -> new TenantNotFoundException("Tenant not found with key: " + tenantKey));
        return getTenantForCurrentUser(tenant.getId());
    }

    // =========================================================================
    // UPDATE
    // =========================================================================

    @Caching(evict = {
        @CacheEvict(value = "tenants", key = "#result.id", condition = "#result != null"),
        @CacheEvict(value = "tenant-key-to-id", key = "#tenantKey"),
        @CacheEvict(value = "tenant-key-info", key = "#tenantKey")
    })
    @Transactional(rollbackFor = Exception.class, transactionManager = "tenantTransactionManager")
    public TenantResponse updateBasicInfo(String tenantKey, TenantBasicInfoRequest req) {
        return updateBasicInfoInternal(
                tenantKey, req, permissionValidator.getCurrentUserEmail(), false);
    }

    @Caching(evict = {
        @CacheEvict(value = "tenants", key = "#result.id", condition = "#result != null"),
        @CacheEvict(value = "tenant-key-to-id", key = "#tenantKey"),
        @CacheEvict(value = "tenant-key-info", key = "#tenantKey")
    })
    @Transactional(rollbackFor = Exception.class, transactionManager = "tenantTransactionManager")
    public TenantResponse updateBasicInfoAsInternal(String tenantKey, TenantBasicInfoRequest req) {
        return updateBasicInfoInternal(tenantKey, req, "internal-service", true);
    }

    private TenantResponse updateBasicInfoInternal(
            String tenantKey, TenantBasicInfoRequest req, String currentUserEmail,
            boolean internalService) {
        if (tenantKey == null || tenantKey.trim().isEmpty()) {
            throw new InvalidTenantKeyException("Tenant key cannot be empty");
        }

        Tenant tenant = tenantRepository.findByTenantKey(tenantKey)
                .orElseThrow(() -> new TenantNotFoundException("Tenant not found with key: " + tenantKey));

        if (!internalService
                && !tenantAccessGuard.allowOwnerOrAdminBreakGlass(
                        tenant.getId(), currentUserEmail, "TENANT_BASIC_INFO_UPDATE")) {
            throw new InsufficientPermissionException(com.chatbot.shared.exceptions.ErrorCode.CANNOT_MANAGE_MEMBERS, "You do not have permission to update tenant information");
        }

        if (req.getName() != null && !req.getName().trim().isEmpty()) {
            tenant.setName(req.getName().trim());
        }
        if (req.getStatus() != null) {
            if (!internalService && !permissionValidator.isAdmin(currentUserEmail)) {
                throw new InsufficientPermissionException(
                        com.chatbot.shared.exceptions.ErrorCode.CANNOT_MANAGE_MEMBERS,
                        "Only ADMIN can change tenant status");
            }
            tenantValidationService.validateStatusTransition(tenant.getStatus(), req.getStatus());
            tenant.setStatus(req.getStatus());
        }
        if (req.getVisibility() != null) {
            tenant.setVisibility(req.getVisibility());
        }
        // NOTE: expiresAt is intentionally NOT updated here.
        // It is managed exclusively by TenantPackageService via the payment flow.
        // Allowing direct modification would bypass payment validation and the cap logic.

        tenantRepository.save(tenant);
        auditLogService.logAction(tenant.getId(), currentUserEmail, "UPDATE_BASIC_INFO",
                "Updated basic info for tenant " + tenantKey);
        return tenantMapper.toResponse(tenant);
    }

    /**
     * Cập nhật thông tin liên hệ. Dùng typed DTO thay vì Map<String,Object>.
     */
    @Caching(evict = {
        @CacheEvict(value = "tenants", key = "#result.id", condition = "#result != null"),
        @CacheEvict(value = "tenant-key-to-id", key = "#tenantKey"),
        @CacheEvict(value = "tenant-key-info", key = "#tenantKey")
    })
    @Transactional(rollbackFor = Exception.class, transactionManager = "tenantTransactionManager")
    public TenantResponse updateContactInfo(String tenantKey, TenantContactInfoRequest req) {
        if (tenantKey == null || tenantKey.trim().isEmpty()) {
            throw new InvalidTenantKeyException("Tenant key cannot be empty");
        }

        Tenant tenant = tenantRepository.findByTenantKey(tenantKey)
                .orElseThrow(() -> new TenantNotFoundException("Tenant not found with key: " + tenantKey));

        String currentUserEmail = permissionValidator.getCurrentUserEmail();
        if (!tenantAccessGuard.allowOwnerOrAdminBreakGlass(
                tenant.getId(), currentUserEmail, "TENANT_CONTACT_INFO_UPDATE")) {
            throw new InsufficientPermissionException(com.chatbot.shared.exceptions.ErrorCode.CANNOT_MANAGE_MEMBERS, "You do not have permission to update tenant contact information");
        }

        TenantProfile profile = tenantProfileRepository.findByTenant_Id(tenant.getId())
                .orElseGet(() -> {
                    TenantProfile p = new TenantProfile();
                    p.setTenant(tenant);
                    return tenantProfileRepository.save(p);
                });

        if (req.email() != null && !req.email().trim().isEmpty()) {
            profile.setContactEmail(req.email().trim());
        }
        if (req.phone() != null && !req.phone().trim().isEmpty()) {
            profile.setContactPhone(req.phone().trim());
        }
        if (req.website() != null && !req.website().trim().isEmpty()) {
            profile.setWebsite(req.website().trim());
        }

        tenantProfileRepository.save(profile);
        auditLogService.logAction(tenant.getId(), currentUserEmail, "UPDATE_CONTACT_INFO",
                "Updated contact info for tenant " + tenantKey);
        return tenantMapper.toResponseWithProfile(tenant, profile);
    }

}
