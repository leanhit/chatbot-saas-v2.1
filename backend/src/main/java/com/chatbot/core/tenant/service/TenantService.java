package com.chatbot.core.tenant.service;

import com.chatbot.shared.address.model.OwnerType;
import com.chatbot.shared.address.service.AddressService;
import com.chatbot.shared.exceptions.ResourceNotFoundException;
import com.chatbot.core.tenant.exception.*;

import java.util.stream.Collectors;

import com.chatbot.core.user.model.User;
import com.chatbot.core.user.repository.UserRepository;
import com.chatbot.core.membership.model.MembershipStatus;
import com.chatbot.core.tenant.dto.*;
import com.chatbot.core.tenant.mapper.TenantMapper;
import com.chatbot.core.tenant.model.*;
import com.chatbot.core.tenant.repository.TenantRepository;
import com.chatbot.core.membership.model.TenantRole;
import com.chatbot.core.membership.repository.TenantMemberRepository;
import com.chatbot.core.membership.model.TenantMember;
import com.chatbot.core.tenant.profile.model.TenantProfile;
import com.chatbot.core.tenant.profile.dto.TenantProfileResponse;
import com.chatbot.core.tenant.profile.repository.TenantProfileRepository;
import com.chatbot.core.user.repository.AuthRepository;
import com.chatbot.core.tenant.profile.service.TenantProfileService;
import com.chatbot.core.membership.event.MemberActivatedEvent;
import com.chatbot.core.message.store.service.AgentProvisioningService;

import com.chatbot.shared.address.dto.AddressDetailResponse;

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

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Collections;
import com.chatbot.shared.utils.DateUtils;

@Service
@RequiredArgsConstructor
@Slf4j
public class TenantService {

    private final TenantRepository tenantRepository;
    private final AuthRepository authRepository;
    private final UserRepository userRepository;
    private final TenantMemberRepository tenantMemberRepository;
    private final TenantPackageService tenantPackageService;
    private final TenantProfileRepository tenantProfileRepository;
    private final TenantProfileService tenantProfileService;
    private final AddressService addressService;
    private final TenantAuditLogService auditLogService;
    private final TenantPermissionValidator permissionValidator;
    private final TenantCleanupService tenantCleanupService;
    private final TenantValidationService tenantValidationService;
    private final AgentProvisioningService agentProvisioningService;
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
            return tenant;
        });

        // 3. Tạo address trực tiếp sau khi tenant transaction đã commit (giống AuthService tạo user address)
        // NOTE: Không dùng event vì @TransactionalEventListener(AFTER_COMMIT) không trigger
        // khi TransactionTemplate tự commit bên trong — active transaction đã kết thúc trước khi event được publish.
        try {
            addressService.getOrCreateSingleAddress(savedTenant.getId(), OwnerType.TENANT, savedTenant.getId());
            log.info("[TenantService] Created empty address for tenant: {}", savedTenant.getId());
        } catch (Exception e) {
            log.error("[TenantService] Failed to create address for tenant {}: {}", savedTenant.getId(), e.getMessage(), e);
        }

        // 4b. Provision Agent profile cho OWNER ngay sau khi transaction commit.
        // Gọi trực tiếp (không qua event) vì TransactionTemplate đã commit rồi.
        try {
            String fullName = (currentUser.getProfile() != null) ? currentUser.getProfile().getFullName() : currentUser.getEmail();
            String avatar  = (currentUser.getProfile() != null) ? currentUser.getProfile().getAvatar()   : null;
            agentProvisioningService.provisionAgent(MemberActivatedEvent.builder()
                    .tenantId(savedTenant.getId())
                    .userId(currentUser.getId())
                    .userEmail(currentUser.getEmail())
                    .userName(fullName)
                    .userAvatar(avatar)
                    .tenantRole(com.chatbot.core.membership.model.TenantRole.OWNER)
                    .build());
            log.info("[TenantService] Provisioned Agent for OWNER userId={} in tenantId={}",
                    currentUser.getId(), savedTenant.getId());
        } catch (Exception e) {
            log.error("[TenantService] Failed to provision Agent for OWNER userId={} in tenantId={}: {}",
                    currentUser.getId(), savedTenant.getId(), e.getMessage(), e);
        }

        // 5. Gán default package trực tiếp (cũng đồng bộ)
        try {
            tenantRepository.findById(savedTenant.getId()).ifPresent(tenant ->
                    tenantPackageService.assignDefaultPackageToTenant(tenant));
            log.info("[TenantService] Assigned default package to tenant: {}", savedTenant.getId());
        } catch (Exception e) {
            log.error("[TenantService] Failed to assign default package to tenant {}: {}", savedTenant.getId(), e.getMessage(), e);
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
        TenantMember owner = TenantMember.builder()
                .tenant(tenant)
                .userId(userId)
                .role(TenantRole.OWNER)
                .status(MembershipStatus.ACTIVE)
                .build();
        tenantMemberRepository.save(owner);
        log.info("[TenantService] Skipping profile creation for tenant: {}", tenant.getId());
    }

    private void handleAddressCreation(Long tenantId) {
        try {
            createEmptyAddressForTenant(tenantId);
            log.info("[TenantService] Created empty address for tenant: {}", tenantId);
        } catch (Exception e) {
            log.error("[TenantService] [MONITORING] Failed to create address for tenant {}: {} - Tenant created but without address. Manual intervention may be required.", 
                    tenantId, e.getMessage(), e);
        }
    }

    private void assignDefaultPackage(Tenant tenant) {
        try {
            tenantPackageService.assignDefaultPackageToTenant(tenant);
        } catch (Exception e) {
            log.error("[TenantService] Failed to assign default package to {}: {}", 
                    tenant.getTenantKey(), e.getMessage(), e);
            throw new BusinessLogicException("Failed to assign default package. Tenant creation rolled back: " + e.getMessage());
        }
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
        // Fallback: Check if tenantKey is a numeric string (tenant ID)
        try {
            Long tenantId = Long.parseLong(tenantKey.trim());
            return tenantRepository.findById(tenantId)
                    .map(tenant -> new TenantKeyInfo(tenant.getId(), tenant.getStatus()))
                    .orElse(null);
        } catch (NumberFormatException ignored) {
            return null;
        }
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
        TenantMember member = tenantMemberRepository
                .findByTenantIdAndUserIdAndStatus(tenantId, userId, MembershipStatus.ACTIVE)
                .orElseThrow(() -> new InsufficientPermissionException("Bạn không có quyền truy cập tenant này"));
        return tenantMapper.toResponse(member.getTenant());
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

        List<Tenant> tenants = tenantMemberRepository
                .findByUserIdWithTenant(userId)
                .stream()
                .map(TenantMember::getTenant)
                .collect(Collectors.toList());

        if (tenants.isEmpty()) return Collections.emptyList();

        List<Long> tenantIds = tenants.stream().map(Tenant::getId).collect(Collectors.toList());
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
        
        // Fix N+1 query: fetch only memberships for the tenants in the current page
        List<TenantMember> userMemberships = tenantIds.isEmpty()
                ? Collections.emptyList()
                : tenantMemberRepository.findByUserIdAndTenantIdIn(userId, tenantIds);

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
            TenantMembershipStatus status = userMemberships.stream()
                    .filter(m -> m.getTenant().getId().equals(tenant.getId()))
                    .findFirst()
                    .map(m -> {
                        if (m.getStatus() == MembershipStatus.PENDING)  return TenantMembershipStatus.PENDING;
                        if (m.getStatus() == MembershipStatus.ACTIVE)   return TenantMembershipStatus.APPROVED;
                        return TenantMembershipStatus.NONE;
                    })
                    .orElse(TenantMembershipStatus.NONE);

            com.chatbot.core.tenant.profile.dto.TenantProfileResponse profile = profilesMap.get(tenant.getId());

            // Fetch province from address if available
            String province = "";
            try {
                AddressDetailResponse address = addressService.getSingleAddressByOwner(tenant.getId(), OwnerType.TENANT, tenant.getId());
                if (address != null && address.province() != null) {
                    province = address.province();
                }
            } catch (Exception e) {
                log.debug("ℹ️ Address not available for tenant ID: {}", tenant.getId());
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
        @CacheEvict(value = "tenants", key = "#tenantId"),
        @CacheEvict(value = "tenant-key-info", allEntries = true)
    })
    @Transactional(transactionManager = "tenantTransactionManager")
    public void suspendTenant(Long tenantId) {
        Tenant tenant = getTenant(tenantId);
        String currentUserEmail = permissionValidator.getCurrentUserEmail();

        if (!permissionValidator.isAdmin(currentUserEmail)) {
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
        @CacheEvict(value = "tenants", key = "#tenantId"),
        @CacheEvict(value = "tenant-key-info", allEntries = true)
    })
    @Transactional(transactionManager = "tenantTransactionManager")
    public void activateTenant(Long tenantId) {
        Tenant tenant = getTenant(tenantId);
        String currentUserEmail = permissionValidator.getCurrentUserEmail();

        if (!permissionValidator.isAdmin(currentUserEmail)) {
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
        @CacheEvict(value = "tenants", key = "#tenantId"),
        @CacheEvict(value = "tenant-key-info", allEntries = true)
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
        @CacheEvict(value = "tenants", key = "#tenantId"),
        @CacheEvict(value = "tenant-key-info", allEntries = true)
    })
    @Transactional(value = "tenantTransactionManager", rollbackFor = Exception.class)
    public void deleteTenant(Long tenantId) {
        Tenant tenant = tenantRepository.findById(tenantId)
                .orElseThrow(() -> new TenantNotFoundException("Tenant not found with ID: " + tenantId));

        String currentUserEmail = permissionValidator.getCurrentUserEmail();

        // Defense-in-depth: kiểm tra quyền ngay tại tầng service
        if (!permissionValidator.isAdminOrOwner(tenantId, currentUserEmail)) {
            throw new InsufficientPermissionException(com.chatbot.shared.exceptions.ErrorCode.CANNOT_DELETE_TENANT, "Only ADMIN or OWNER can delete tenant");
        }

        tenant.setStatus(TenantStatus.DELETED);
        tenant.softDelete();
        tenantRepository.save(tenant);

        auditLogService.logAction(tenantId, currentUserEmail, "DELETE_TENANT", "Tenant soft-deleted");
        log.info("[TenantService] Tenant {} soft-deleted by {}", tenantId, currentUserEmail);

        // Cleanup related data asynchronously
        try {
            tenantCleanupService.cleanupTenantData(tenantId);
        } catch (Exception e) {
            log.error("[TenantService] Error during tenant data cleanup for tenant: {}", tenantId, e);
            // Don't fail the delete operation if cleanup fails
            // The cleanup can be retried via scheduled job
        }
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
        if (tenantKey == null || tenantKey.trim().isEmpty()) {
            throw new InvalidTenantKeyException("Tenant key cannot be empty");
        }

        Tenant tenant = tenantRepository.findByTenantKey(tenantKey)
                .orElseThrow(() -> new TenantNotFoundException("Tenant not found with key: " + tenantKey));

        String currentUserEmail = permissionValidator.getCurrentUserEmail();
        if (!permissionValidator.isAdminOrOwner(tenant.getId(), currentUserEmail)) {
            throw new InsufficientPermissionException(com.chatbot.shared.exceptions.ErrorCode.CANNOT_MANAGE_MEMBERS, "You do not have permission to update tenant information");
        }

        if (req.getName() != null && !req.getName().trim().isEmpty()) {
            tenant.setName(req.getName().trim());
        }
        if (req.getStatus() != null) {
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
        if (!permissionValidator.isAdminOrOwner(tenant.getId(), currentUserEmail)) {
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



    // =========================================================================
    // PRIVATE HELPERS
    // =========================================================================

    private void createEmptyAddressForTenant(Long tenantId) {
        addressService.getOrCreateSingleAddress(tenantId, OwnerType.TENANT, tenantId);
        log.info("[TenantService] Created empty address for tenant: {}", tenantId);
    }
}
