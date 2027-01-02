package com.chatbot.core.membership.service;

import com.chatbot.core.user.model.User;
import com.chatbot.core.user.repository.UserRepository;
import com.chatbot.core.user.repository.AuthRepository;
import com.chatbot.core.membership.dto.*;
import com.chatbot.core.membership.model.*;
import com.chatbot.core.membership.mapper.MembershipMapper;
import com.chatbot.core.membership.event.MemberDeactivatedEvent;
import com.chatbot.core.membership.repository.TenantMemberRepository;
import com.chatbot.core.tenant.model.Tenant;
import com.chatbot.core.tenant.repository.TenantRepository;
import com.chatbot.core.tenant.guard.TenantAccessGuard;
import com.chatbot.core.tenant.service.TenantAuditLogService;
import com.chatbot.core.tenant.guard.TenantPermissionValidator;
import com.chatbot.core.tenant.exception.BusinessLogicException;
import com.chatbot.core.kernel.tenant.exception.InsufficientPermissionException;
import com.chatbot.core.tenant.exception.TenantNotFoundException;
import com.chatbot.shared.exceptions.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Caching;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.Optional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true, transactionManager = "tenantTransactionManager")
@Slf4j
public class TenantMemberService {

    private final TenantMemberRepository memberRepo;
    private final TenantRepository tenantRepo;
    private final TenantAuditLogService auditLogService;
    private final TenantPermissionValidator permissionValidator;
    private final TenantAccessGuard tenantAccessGuard;
    private final UserRepository userRepository; // Added for application-level join
    private final AuthRepository authRepository;
    private final ApplicationEventPublisher eventPublisher;
    private final MembershipMapper membershipMapper;

    /* ================= LIST ================= */

    public Page<MemberResponse> listMembers(Long tenantId, Pageable pageable) {
        return memberRepo
                .findByTenant_IdAndStatus(tenantId, MembershipStatus.ACTIVE, pageable)
                .map(this::toResponse);
    }

    /* ================= GET ================= */

    public MemberResponse getMember(Long tenantId, Long userId) {
        return getMemberEntity(tenantId, userId)
                .map(this::toResponse)
                .orElseThrow(() -> new ResourceNotFoundException("Member not found"));
    }

    public boolean isActiveMember(Long tenantId, Long userId) {
        return memberRepo.existsByTenantIdAndUserIdAndStatus(
                tenantId, userId, MembershipStatus.ACTIVE);
    }

    /** GET /tenants/{tenantId}/members/me */
    public MemberResponse getMyMember(Long tenantId) {
        String email = permissionValidator.getCurrentUserEmail();
        Long userId = authRepository.findByEmail(email)
                .map(User::getId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        return getMember(tenantId, userId);
    }

    /* ================= UPDATE ================= */

    @Caching(evict = {
        @CacheEvict(value = "tenant-roles", allEntries = true)
    })
    @Transactional(transactionManager = "tenantTransactionManager")
    public void updateRole(Long tenantId, Long targetUserId, TenantRole newRole) {
        // Lấy actor (người thực hiện request) từ SecurityContext
        String actorEmail = getCurrentUserEmail();

        // Kiểm tra quyền của ACTOR, không phải của target
        if (!canManageMembers(tenantId, actorEmail)) {
            throw new InsufficientPermissionException(com.chatbot.shared.exceptions.ErrorCode.CANNOT_MANAGE_MEMBERS, "Insufficient permission to manage members");
        }

        // Kiểm tra actor có thể gán role này không (Dùng Validator chung)
        boolean canAssignRole = permissionValidator.canAssignRole(
                tenantId, actorEmail, newRole == TenantRole.OWNER)
                || tenantAccessGuard.allowAdminBreakGlass(
                        tenantId, actorEmail, "TENANT_MEMBER_ROLE_ASSIGN");
        if (!canAssignRole) {
            throw new InsufficientPermissionException(com.chatbot.shared.exceptions.ErrorCode.CANNOT_ASSIGN_ROLE, "Cannot assign role higher than your current permissions");
        }

        TenantMember targetMember = memberRepo.findByTenantIdAndUserIdWithLock(tenantId, targetUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Member not found"));

        if (targetMember.getRole() == TenantRole.OWNER) {
            throw new BusinessLogicException(com.chatbot.shared.exceptions.ErrorCode.CANNOT_CHANGE_OWNER_ROLE, "Cannot change OWNER role");
        }

        targetMember.setRole(newRole);

        auditLogService.logAction(tenantId, actorEmail, "UPDATE_MEMBER_ROLE",
                "Changed userId=" + targetUserId + " role to " + newRole);
    }

    /**
     * Transfer ownership from current owner to another member
     */
    @Caching(evict = {
        @CacheEvict(value = "tenant-roles", allEntries = true)
    })
    @Transactional(transactionManager = "tenantTransactionManager")
    public void transferOwnership(Long tenantId, Long newOwnerId) {
        String actorEmail = getCurrentUserEmail();

        // Get current owner
        Long actorUserId = authRepository.findByEmail(actorEmail)
                .map(User::getId)
                .orElseThrow(() -> new ResourceNotFoundException("Current user not found"));

        TenantMember currentOwner = memberRepo.findByTenantIdAndUserIdWithLock(tenantId, actorUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Current user not found"));

        // Only current owner can transfer ownership
        if (currentOwner.getRole() != TenantRole.OWNER) {
            throw new InsufficientPermissionException(com.chatbot.shared.exceptions.ErrorCode.CANNOT_MANAGE_MEMBERS, "Only OWNER can transfer ownership");
        }

        // Get new owner
        TenantMember newOwner = memberRepo.findByTenantIdAndUserIdWithLock(tenantId, newOwnerId)
                .orElseThrow(() -> new ResourceNotFoundException("New owner not found"));

        // Validate new owner is an active member
        if (newOwner.getStatus() != MembershipStatus.ACTIVE) {
            throw new BusinessLogicException(com.chatbot.shared.exceptions.ErrorCode.BAD_REQUEST, "New owner must be an active member");
        }

        // Cannot transfer to self
        if (actorUserId.equals(newOwnerId)) {
            throw new BusinessLogicException(com.chatbot.shared.exceptions.ErrorCode.BAD_REQUEST, "Cannot transfer ownership to yourself");
        }

        // Perform transfer
        currentOwner.setRole(TenantRole.EDITOR); // Demote current owner to EDITOR
        newOwner.setRole(TenantRole.OWNER); // Promote new member to OWNER

        auditLogService.logAction(tenantId, actorEmail, "TRANSFER_OWNERSHIP",
                "Transferred ownership from userId=" + actorUserId + " to userId=" + newOwnerId);
    }

    /* ================= DELETE ================= */

    @Caching(evict = {
        @CacheEvict(value = "tenant-roles", allEntries = true)
    })
    @Transactional(transactionManager = "tenantTransactionManager")
    public void removeMember(Long tenantId, Long targetUserId) {
        String actorEmail = getCurrentUserEmail();

        if (!canManageMembers(tenantId, actorEmail)) {
            throw new InsufficientPermissionException(com.chatbot.shared.exceptions.ErrorCode.CANNOT_MANAGE_MEMBERS, "Insufficient permission to remove members");
        }

        TenantMember targetMember = memberRepo.findByTenantIdAndUserIdWithLock(tenantId, targetUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Member not found"));

        if (targetMember.getRole() == TenantRole.OWNER) {
            throw new BusinessLogicException(com.chatbot.shared.exceptions.ErrorCode.CANNOT_REMOVE_OWNER, "Cannot remove OWNER from tenant");
        }

        memberRepo.delete(targetMember);

        auditLogService.logAction(tenantId, actorEmail, "REMOVE_MEMBER",
                "Removed userId=" + targetUserId);

        // Publish event to deactivate Agent profile after transaction commits
        eventPublisher.publishEvent(MemberDeactivatedEvent.builder()
                .tenantId(tenantId)
                .userId(targetUserId)
                .build());
        log.info("[TenantMemberService] Published MemberDeactivatedEvent for userId={}, tenantId={}",
                targetUserId, tenantId);
    }

    /* ================= HELPERS ================= */

    Optional<TenantMember> getMemberEntity(Long tenantId, Long userId) {
        return memberRepo.findByTenant_IdAndUserId(tenantId, userId);
    }

    TenantMember getMemberEntityRequired(Long tenantId, Long userId) {
        return getMemberEntity(tenantId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Member not found"));
    }

    /**
     * Kiểm tra ACTOR (người thực hiện request) có quyền quản lý members không.
     * Phải check role của actor, không phải target.
     */
    private boolean canManageMembers(Long tenantId, String actorEmail) {
        try {
            Long actorUserId = authRepository.findByEmail(actorEmail)
                    .map(User::getId)
                    .orElse(null);
            if (actorUserId == null) return false;

            Optional<TenantMember> actorMembership = memberRepo
                    .findByTenantIdAndUserIdAndStatus(tenantId, actorUserId, MembershipStatus.ACTIVE);
            if (actorMembership.isEmpty()) return false;

            TenantMember actor = actorMembership.get();
            // System ADMIN break-glass đi qua TenantAccessGuard để ghi audit log
            if (tenantAccessGuard.allowAdminBreakGlass(tenantId, actorEmail, "TENANT_MEMBER_MANAGE")) {
                return true;
            }
            // OWNER của tenant có quyền quản lý member
            return actor.getRole() == TenantRole.OWNER;

        } catch (Exception e) {
            log.error("Error checking manage-member permission for actor={}: {}", actorEmail, e.getMessage());
            return false;
        }
    }



    private String getCurrentUserEmail() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated()) {
            throw new InsufficientPermissionException(com.chatbot.shared.exceptions.ErrorCode.USER_NOT_AUTHENTICATED, "User not authenticated");
        }
        return auth.getName();
    }

    /**
     * Get current user's role in the tenant
     * @param tenantId The tenant ID
     * @return The user's role, or NONE if not a member
     */
    public TenantRole getCurrentUserRole(Long tenantId) {
        String email = getCurrentUserEmail();
        Long userId = authRepository.findByEmail(email)
                .map(User::getId)
                .orElse(null);

        if (userId == null) {
            return TenantRole.NONE;
        }

        return memberRepo.findByTenantIdAndUserId(tenantId, userId)
                .map(TenantMember::getRole)
                .orElse(TenantRole.NONE);
    }

    private MemberResponse toResponse(TenantMember m) {
        User user = userRepository.findById(m.getUserId())
                .orElse(null);
        return membershipMapper.toMemberResponse(m, user);
    }

    public Long getTenantIdByKey(String tenantKey) {
        return tenantRepo.findByTenantKey(tenantKey)
                .map(Tenant::getId)
                .orElseThrow(() -> new TenantNotFoundException("Tenant not found with key: " + tenantKey));
    }
}
