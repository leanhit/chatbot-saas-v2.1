package com.chatbot.core.membership.service;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.chatbot.core.membership.dto.BulkInvitationRequest;
import com.chatbot.core.membership.dto.InviteMemberRequest;
import com.chatbot.core.membership.dto.InvitationResponse;
import com.chatbot.core.membership.event.MemberActivatedEvent;
import com.chatbot.core.tenant.model.Tenant;
import com.chatbot.core.tenant.repository.TenantRepository;
import com.chatbot.core.tenant.exception.TenantNotFoundException;
import com.chatbot.core.tenant.exception.BusinessLogicException;
import com.chatbot.core.kernel.tenant.exception.InsufficientPermissionException;
import com.chatbot.core.membership.model.TenantInvitation;
import com.chatbot.core.membership.model.TenantMember;
import com.chatbot.core.membership.model.InvitationStatus;
import com.chatbot.core.membership.model.MembershipStatus;
import com.chatbot.core.membership.model.TenantRole;
import com.chatbot.core.membership.mapper.MembershipMapper;
import com.chatbot.core.membership.repository.TenantInvitationRepository;
import com.chatbot.core.membership.repository.TenantMemberRepository;
import com.chatbot.core.tenant.service.TenantAuditLogService;
import com.chatbot.core.tenant.guard.TenantPermissionValidator;
import com.chatbot.core.tenant.guard.TenantAccessGuard;
import com.chatbot.core.user.model.User;
import com.chatbot.core.user.repository.UserRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;
import com.chatbot.shared.utils.DateUtils;

@Service
@RequiredArgsConstructor
@Transactional(transactionManager = "tenantTransactionManager")
@Slf4j
public class TenantInvitationService {

    private final TenantInvitationRepository invitationRepo;
    private final TenantRepository tenantRepo;
    private final TenantMemberRepository memberRepo;
    private final UserRepository userRepo;
    private final TenantNotificationService notificationService;
    private final TenantAuditLogService auditLogService;
    private final TenantPermissionValidator permissionValidator;
    private final TenantAccessGuard tenantAccessGuard;
    private final ApplicationEventPublisher eventPublisher;
    private final MembershipMapper membershipMapper;

    /**
     * Admin thực hiện mời user vào tenant.
     */
    @Transactional(transactionManager = "tenantTransactionManager")
    public void inviteMember(Long tenantId, InviteMemberRequest request, User admin) {
        if (!tenantAccessGuard.allowOwnerOrAdminBreakGlass(
                tenantId, admin.getEmail(), "TENANT_INVITATION_CREATE")) {
            throw new InsufficientPermissionException(com.chatbot.shared.exceptions.ErrorCode.INVITATION_PERMISSION_DENIED, "Only Admin or Tenant Owner can invite members");
        }

        boolean canAssignRole = permissionValidator.canAssignRole(
                tenantId, admin.getEmail(), request.role() == TenantRole.OWNER)
                || tenantAccessGuard.allowAdminBreakGlass(
                        tenantId, admin.getEmail(), "TENANT_INVITATION_ROLE_ASSIGN");
        if (!canAssignRole) {
            throw new InsufficientPermissionException(com.chatbot.shared.exceptions.ErrorCode.CANNOT_ASSIGN_ROLE, "You do not have permission to invite others with role " + request.role());
        }

        Tenant tenant = tenantRepo.findById(tenantId)
            .orElseThrow(() -> new TenantNotFoundException("Tenant not found"));

        // Use generic message to avoid user enumeration vulnerability
        User userToBeInvited = userRepo.findByEmail(request.email().toLowerCase())
            .orElseThrow(() -> new BusinessLogicException(
                com.chatbot.shared.exceptions.ErrorCode.USER_NOT_FOUND_FOR_INVITATION, "User not found. Please register before being invited."));

        if (memberRepo.existsByTenantIdAndUserId(tenantId, userToBeInvited.getId())) {
            throw new BusinessLogicException(com.chatbot.shared.exceptions.ErrorCode.ALREADY_MEMBER, "User is already a member of this organization");
        }

        // Check for pending invitations that are not expired
        List<TenantInvitation> pendingInvitations = invitationRepo.findByTenantIdAndEmailAndStatus(
            tenantId, request.email().toLowerCase(), InvitationStatus.PENDING);
        boolean hasValidPendingInvitation = pendingInvitations.stream()
            .anyMatch(inv -> inv.getExpiresAt() == null || inv.getExpiresAt().isAfter(DateUtils.nowUtcLocalDateTime()));
        
        if (hasValidPendingInvitation) {
            throw new BusinessLogicException(com.chatbot.shared.exceptions.ErrorCode.INVITATION_ALREADY_PENDING, "There is already a pending invitation for this email");
        }

        int expiryDays = request.expiryDays() > 0 ? request.expiryDays() : 7;
        TenantInvitation invitation = TenantInvitation.builder()
            .tenant(tenant)
            .email(request.email().toLowerCase())
            .role(request.role())
            .token(UUID.randomUUID().toString())
            .status(InvitationStatus.PENDING)
            .expiresAt(DateUtils.nowUtcLocalDateTime().plusDays(expiryDays))
            .invitedByUserId(admin.getId()) // Application-level join: store userId instead of User object
            .build();

        invitation = invitationRepo.save(invitation);

        notificationService.sendInvitationNotification(
            tenantId,
            tenant.getName(),
            request.email(),
            request.role().toString(),
            invitation.getToken(),
            admin.getEmail()
        );

        auditLogService.logAction(tenantId, admin.getEmail(), "INVITE_MEMBER",
            "Invited " + request.email() + " as " + request.role());
    }

    /**
     * Lấy danh sách lời mời của một Tenant.
     */
    @Transactional(readOnly = true, transactionManager = "tenantTransactionManager")
    public List<InvitationResponse> listInvitations(Long tenantId) {
        String currentUserEmail = permissionValidator.getCurrentUserEmail();
        if (!tenantAccessGuard.allowOwnerOrAdminBreakGlass(
                tenantId, currentUserEmail, "TENANT_INVITATION_LIST")) {
            throw new InsufficientPermissionException(com.chatbot.shared.exceptions.ErrorCode.INVITATION_PERMISSION_DENIED, "Only Admin or Tenant Owner can view invitation list");
        }

        return invitationRepo.findByTenantId(tenantId).stream()
                .map(this::convertToResponse)
                .collect(Collectors.toList());
    }

    /**
     * Lấy danh sách lời mời đang chờ xử lý của user (chỉ hiển thị chưa hết hạn).
     */
    @Transactional(readOnly = true, transactionManager = "tenantTransactionManager")
    public List<InvitationResponse> getMyPendingInvitations(User user) {
        return invitationRepo.findByEmailAndStatus(user.getEmail(), InvitationStatus.PENDING)
                .stream()
                .filter(inv -> inv.getExpiresAt() == null || inv.getExpiresAt().isAfter(DateUtils.nowUtcLocalDateTime()))
                .map(this::convertToResponse)
                .collect(Collectors.toList());
    }

    /**
     * User chấp nhận lời mời qua token.
     */
    @Transactional(transactionManager = "tenantTransactionManager")
    public void acceptInvitation(String token, User user) {
        TenantInvitation invitation = invitationRepo.findByTokenWithLock(token)
            .orElseThrow(() -> new BusinessLogicException(com.chatbot.shared.exceptions.ErrorCode.INVITATION_INVALID, "Invitation is invalid or has been revoked"));

        if (invitation.getStatus() != InvitationStatus.PENDING) {
            throw new BusinessLogicException(com.chatbot.shared.exceptions.ErrorCode.INVITATION_NOT_PENDING, "This invitation is no longer pending");
        }

        if (invitation.getExpiresAt() != null && invitation.getExpiresAt().isBefore(DateUtils.nowUtcLocalDateTime())) {
            throw new BusinessLogicException(com.chatbot.shared.exceptions.ErrorCode.INVITATION_EXPIRED, "This invitation has expired");
        }

        if (!invitation.getEmail().equalsIgnoreCase(user.getEmail())) {
            throw new InsufficientPermissionException(com.chatbot.shared.exceptions.ErrorCode.CANNOT_ACCEPT_INVITATION, "You do not have permission to accept this invitation");
        }

        if (memberRepo.existsByTenant_IdAndUserIdAndStatus(
                invitation.getTenant().getId(), user.getId(), MembershipStatus.ACTIVE)) {
            throw new BusinessLogicException(
                    com.chatbot.shared.exceptions.ErrorCode.ALREADY_MEMBER,
                    "User is already a member of this tenant");
        }

        memberRepo.save(TenantMember.builder()
            .tenant(invitation.getTenant())
            .userId(user.getId()) // Application-level join: store userId instead of User object
            .role(invitation.getRole())
            .status(MembershipStatus.ACTIVE)
            .joinedAt(DateUtils.nowUtcLocalDateTime())
            .build());

        invitation.setStatus(InvitationStatus.ACCEPTED);
        invitationRepo.save(invitation);

        Long tenantId = invitation.getTenant().getId();

        notificationService.sendInvitationAcceptedNotification(
            tenantId,
            invitation.getTenant().getName(),
            user.getEmail(),
            invitation.getRole().toString()
        );

        auditLogService.logAction(tenantId, user.getEmail(), "ACCEPT_INVITATION",
            "Accepted invitation as " + invitation.getRole());

        // Publish event to auto-provision Agent profile after transaction commits
        String fullName = (user.getProfile() != null) ? user.getProfile().getFullName() : user.getEmail();
        String avatar = (user.getProfile() != null) ? user.getProfile().getAvatar() : null;
        eventPublisher.publishEvent(MemberActivatedEvent.builder()
            .tenantId(tenantId)
            .userId(user.getId())
            .userEmail(user.getEmail())
            .userName(fullName)
            .userAvatar(avatar)
            .tenantRole(invitation.getRole())
            .build());
        log.info("[TenantInvitationService] Published MemberActivatedEvent for userId={}, tenantId={}",
            user.getId(), tenantId);
    }

    /**
     * User từ chối lời mời.
     */
    @Transactional(transactionManager = "tenantTransactionManager")
    public void rejectInvitation(String token, User user) {
        TenantInvitation invitation = invitationRepo.findByTokenWithLock(token)
            .orElseThrow(() -> new BusinessLogicException(com.chatbot.shared.exceptions.ErrorCode.INVITATION_NOT_FOUND, "Invitation not found"));
        if (invitation.getStatus() != InvitationStatus.PENDING) {
            throw new BusinessLogicException(
                    com.chatbot.shared.exceptions.ErrorCode.INVITATION_NOT_PENDING,
                    "This invitation is no longer pending");
        }

        if (!invitation.getEmail().equalsIgnoreCase(user.getEmail())) {
            throw new InsufficientPermissionException(com.chatbot.shared.exceptions.ErrorCode.CANNOT_REJECT_INVITATION, "You do not have permission to reject this invitation");
        }

        invitation.setStatus(InvitationStatus.REJECTED);
        invitationRepo.save(invitation);

        auditLogService.logAction(invitation.getTenant().getId(), user.getEmail(), "REJECT_INVITATION",
            "Rejected invitation for tenant " + invitation.getTenant().getName());
    }

    /**
     * Admin thu hồi lời mời.
     */
    @Transactional(transactionManager = "tenantTransactionManager")
    public void revokeInvitation(Long tenantId, Long invitationId) {
        String currentUserEmail = permissionValidator.getCurrentUserEmail();
        if (!tenantAccessGuard.allowOwnerOrAdminBreakGlass(
                tenantId, currentUserEmail, "TENANT_INVITATION_REVOKE")) {
            throw new InsufficientPermissionException(com.chatbot.shared.exceptions.ErrorCode.CANNOT_REVOKE_INVITATION, "Only Admin or Tenant Owner can revoke invitations");
        }

        TenantInvitation invitation = invitationRepo.findByIdAndTenantIdWithLock(invitationId, tenantId)
                .orElseThrow(() -> new BusinessLogicException(com.chatbot.shared.exceptions.ErrorCode.INVITATION_NOT_FOUND_IN_TENANT, "Invitation not found in this organization"));
        if (invitation.getStatus() != InvitationStatus.PENDING) {
            throw new BusinessLogicException(
                    com.chatbot.shared.exceptions.ErrorCode.INVITATION_NOT_PENDING,
                    "This invitation is no longer pending");
        }

        invitation.setStatus(InvitationStatus.REVOKED);
        invitationRepo.save(invitation);

        auditLogService.logAction(tenantId, currentUserEmail, "REVOKE_INVITATION",
            "Revoked invitation id=" + invitationId + " for " + invitation.getEmail());
    }

    /**
     * Bulk invite members.
     */
    @Transactional(transactionManager = "tenantTransactionManager")
    public List<com.chatbot.core.membership.dto.BulkInviteResult> bulkInviteUsers(String tenantKey, List<BulkInvitationRequest.Invitation> invitations) {
        String currentUserEmail = permissionValidator.getCurrentUserEmail();

        Tenant tenant = tenantRepo.findByTenantKey(tenantKey)
                .orElseThrow(() -> new TenantNotFoundException("Tenant not found"));

        if (!tenantAccessGuard.allowOwnerOrAdminBreakGlass(
                tenant.getId(), currentUserEmail, "TENANT_BULK_INVITATION_CREATE")) {
            throw new InsufficientPermissionException(com.chatbot.shared.exceptions.ErrorCode.INVITATION_PERMISSION_DENIED, "Insufficient permission for bulk invitation");
        }

        User adminUser = userRepo.findByEmail(currentUserEmail)
                .orElseThrow(() -> new InsufficientPermissionException(com.chatbot.shared.exceptions.ErrorCode.INVITATION_PERMISSION_DENIED, "User not found"));

        List<com.chatbot.core.membership.dto.BulkInviteResult> results = new java.util.ArrayList<>();
        for (BulkInvitationRequest.Invitation invite : invitations) {
            try {
                InviteMemberRequest request = InviteMemberRequest.builder()
                        .email(invite.email())
                        .role(com.chatbot.core.membership.model.TenantRole.valueOf(invite.role().toUpperCase()))
                        .build();
                inviteMember(tenant.getId(), request, adminUser);
                results.add(new com.chatbot.core.membership.dto.BulkInviteResult(invite.email(), "SENT"));
                auditLogService.logAction(tenant.getId(), currentUserEmail, "BULK_INVITE",
                        "Invited " + invite.email());
            } catch (Exception e) {
                log.error("[TenantInvitationService] Bulk invite failed for {}: {}", invite.email(), e.getMessage());
                results.add(new com.chatbot.core.membership.dto.BulkInviteResult(invite.email(), "FAILED: " + e.getMessage()));
            }
        }
        return results;
    }

    /* ================= HELPERS ================= */

    private InvitationResponse convertToResponse(TenantInvitation invitation) {
        User invitedByUser = null;
        if (invitation.getInvitedByUserId() != null) {
            invitedByUser = userRepo.findById(invitation.getInvitedByUserId()).orElse(null);
        }
        return membershipMapper.toInvitationResponse(invitation, invitedByUser);
    }

    private String getCurrentUserEmailSafe() {
        try {
            org.springframework.security.core.Authentication auth =
                org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication();
            if (auth != null && auth.isAuthenticated()) return auth.getName();
        } catch (Exception e) {
            log.warn("⚠️ Failed to retrieve current user email: {}", e.getMessage());
        }
        return "system";
    }
}