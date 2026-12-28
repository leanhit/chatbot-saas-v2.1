package com.chatbot.core.membership.service;

import com.chatbot.core.user.model.User;
import com.chatbot.core.user.repository.UserRepository;
import com.chatbot.core.tenant.model.Tenant;
import com.chatbot.core.tenant.repository.TenantRepository;
import com.chatbot.core.membership.dto.*;
import com.chatbot.core.membership.model.*;
import com.chatbot.core.membership.mapper.MembershipMapper;
import com.chatbot.core.membership.repository.TenantMemberRepository;
import com.chatbot.core.membership.repository.TenantJoinRequestRepository;
import com.chatbot.core.membership.event.MemberActivatedEvent;
import com.chatbot.core.tenant.service.TenantAuditLogService;
import com.chatbot.core.tenant.exception.BusinessLogicException;
import com.chatbot.core.tenant.exception.TenantNotFoundException;
import com.chatbot.core.kernel.tenant.exception.InsufficientPermissionException;
import com.chatbot.core.kernel.tenant.TenantPermissionValidator;
import com.chatbot.core.kernel.tenant.TenantAccessGuard;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import com.chatbot.shared.utils.DateUtils;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true, transactionManager = "tenantTransactionManager")
@Slf4j
public class TenantJoinRequestService {

    private final TenantMemberRepository memberRepo;
    private final TenantJoinRequestRepository joinRequestRepo;
    private final TenantRepository tenantRepo;
    private final TenantNotificationService notificationService;
    private final TenantAuditLogService auditLogService;
    private final UserRepository userRepo; // Added for application-level join
    private final TenantPermissionValidator permissionValidator;
    private final TenantAccessGuard tenantAccessGuard;
    private final ApplicationEventPublisher eventPublisher;
    private final MembershipMapper membershipMapper;

    /* ================= REQUEST ================= */

    @Transactional(transactionManager = "tenantTransactionManager")
    public void requestToJoin(Long tenantId, User user) {
        if (memberRepo.existsByTenant_IdAndUserIdAndStatus(
                tenantId, user.getId(), MembershipStatus.ACTIVE)) {
            throw new BusinessLogicException(com.chatbot.shared.exceptions.ErrorCode.ALREADY_MEMBER, "You are already a member of this tenant");
        }

        java.util.Optional<TenantJoinRequest> existingOpt = joinRequestRepo.findByTenant_IdAndUserId(tenantId, user.getId());
        TenantJoinRequest joinRequest;
        if (existingOpt.isPresent()) {
            joinRequest = existingOpt.get();
            if (joinRequest.getStatus() == MembershipStatus.PENDING) {
                throw new BusinessLogicException(com.chatbot.shared.exceptions.ErrorCode.JOIN_REQUEST_ALREADY_SENT, "You have already sent a join request for this tenant");
            }
            joinRequest.setStatus(MembershipStatus.PENDING);
            joinRequest.setCreatedAt(DateUtils.nowUtcLocalDateTime());
        } else {
            Tenant tenant = tenantRepo.findById(tenantId)
                    .orElseThrow(() -> new TenantNotFoundException("Không tìm thấy tenant"));

            joinRequest = TenantJoinRequest.builder()
                    .tenant(tenant)
                    .userId(user.getId()) // Application-level join: store userId instead of User object
                    .status(MembershipStatus.PENDING)
                    .build();
        }

        joinRequestRepo.save(joinRequest);

        notificationService.sendJoinRequestNotification(
            tenantId,
            joinRequest.getTenant().getName(),
            user.getEmail(),
            user.getEmail()
        );

        auditLogService.logAction(tenantId, user.getEmail(), "REQUEST_JOIN",
            "User requested to join tenant");
    }

    /* ================= LIST ================= */

    public List<MemberResponse> getPendingRequests(Long tenantId) {
        String currentUserEmail = permissionValidator.getCurrentUserEmail();
        if (!tenantAccessGuard.allowOwnerOrAdminBreakGlass(
                tenantId, currentUserEmail, "TENANT_JOIN_REQUEST_LIST")) {
            throw new InsufficientPermissionException(com.chatbot.shared.exceptions.ErrorCode.CANNOT_VIEW_JOIN_REQUESTS, "Only Admin or Tenant Owner can view join request list");
        }

        return joinRequestRepo.findByTenant_IdOrderByCreatedAtDesc(tenantId)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    /* ================= UPDATE ================= */

    @Transactional(transactionManager = "tenantTransactionManager")
    public void updateStatus(Long tenantId, Long requestId, MembershipStatus status) {
        String actorEmail = permissionValidator.getCurrentUserEmail();
        if (!tenantAccessGuard.allowOwnerOrAdminBreakGlass(
                tenantId, actorEmail, "TENANT_JOIN_REQUEST_UPDATE")) {
            throw new InsufficientPermissionException(com.chatbot.shared.exceptions.ErrorCode.CANNOT_APPROVE_JOIN_REQUESTS, "Only Admin or Tenant Owner can approve join requests");
        }

        TenantJoinRequest request = joinRequestRepo.findByIdWithLock(requestId)
                .orElseThrow(() -> new BusinessLogicException(
                        com.chatbot.shared.exceptions.ErrorCode.JOIN_REQUEST_NOT_FOUND,
                        "Join request not found"));
        if (!request.getTenant().getId().equals(tenantId)
                || request.getStatus() != MembershipStatus.PENDING) {
            throw new BusinessLogicException(
                    com.chatbot.shared.exceptions.ErrorCode.INVALID_JOIN_REQUEST,
                    "Invalid join request");
        }

        if (status == MembershipStatus.ACTIVE || status == MembershipStatus.APPROVED) {
            // Application-level join: fetch user by userId
            User user = userRepo.findById(request.getUserId()).orElse(null);
            
            if (user != null && !memberRepo.existsByTenant_IdAndUserIdAndStatus(
                    tenantId, request.getUserId(), MembershipStatus.ACTIVE)) {
                memberRepo.save(TenantMember.builder()
                        .tenant(request.getTenant())
                        .userId(request.getUserId()) // Application-level join: store userId instead of User object
                        .role(TenantRole.MEMBER)
                        .status(MembershipStatus.ACTIVE)
                        .joinedAt(DateUtils.nowUtcLocalDateTime())
                        .build());

                notificationService.sendJoinRequestApprovedNotification(
                    request.getTenant().getId(),
                    request.getTenant().getName(),
                    user.getEmail()
                );

                auditLogService.logAction(tenantId, actorEmail, "APPROVE_JOIN_REQUEST",
                    "Approved join request from " + user.getEmail());

                // Publish event to auto-provision Agent profile after transaction commits
                String fullName = (user.getProfile() != null) ? user.getProfile().getFullName() : user.getEmail();
                String avatar = (user.getProfile() != null) ? user.getProfile().getAvatar() : null;
                eventPublisher.publishEvent(MemberActivatedEvent.builder()
                    .tenantId(tenantId)
                    .userId(user.getId())
                    .userEmail(user.getEmail())
                    .userName(fullName)
                    .userAvatar(avatar)
                    .tenantRole(TenantRole.MEMBER)
                    .build());
                log.info("[TenantJoinRequestService] Published MemberActivatedEvent for userId={}, tenantId={}",
                    user.getId(), tenantId);
            }
            request.setStatus(MembershipStatus.APPROVED);
            joinRequestRepo.save(request);

        } else if (status == MembershipStatus.REJECTED) {
            // Application-level join: fetch user by userId
            User user = userRepo.findById(request.getUserId()).orElse(null);
            String userEmail = user != null ? user.getEmail() : "unknown";
            
            request.setStatus(MembershipStatus.REJECTED);
            joinRequestRepo.save(request);
            auditLogService.logAction(tenantId, actorEmail, "REJECT_JOIN_REQUEST",
                "Rejected join request from " + userEmail);
        } else {
            throw new BusinessLogicException(com.chatbot.shared.exceptions.ErrorCode.INVALID_STATUS_TRANSITION, "Invalid status: " + status);
        }
    }

    /**
     * User tự hủy yêu cầu tham gia của mình.
     */
    @Transactional(transactionManager = "tenantTransactionManager")
    public void cancelUserRequest(Long requestId, User user) {
        TenantJoinRequest request = joinRequestRepo.findByIdWithLock(requestId)
                .orElseThrow(() -> new BusinessLogicException(com.chatbot.shared.exceptions.ErrorCode.JOIN_REQUEST_NOT_FOUND, "Join request not found"));

        if (!request.getUserId().equals(user.getId())) {
            throw new InsufficientPermissionException(com.chatbot.shared.exceptions.ErrorCode.CANNOT_CANCEL_OTHERS_REQUEST, "You cannot cancel other people's requests");
        }

        if (request.getStatus() != MembershipStatus.PENDING) {
            throw new BusinessLogicException(com.chatbot.shared.exceptions.ErrorCode.CANNOT_CANCEL_NON_PENDING, "Can only cancel pending requests");
        }

        Long tenantId = request.getTenant().getId();
        joinRequestRepo.delete(request);

        auditLogService.logAction(tenantId, user.getEmail(), "CANCEL_JOIN_REQUEST",
            "User cancelled their own join request");
    }

    /* ================= HELPERS ================= */

    private TenantJoinRequest getPendingRequest(Long tenantId, Long requestId) {
        TenantJoinRequest request = joinRequestRepo.findByIdWithLock(requestId)
                .orElseThrow(() -> new BusinessLogicException(com.chatbot.shared.exceptions.ErrorCode.JOIN_REQUEST_NOT_FOUND, "Join request not found"));

        if (!request.getTenant().getId().equals(tenantId)
                || request.getStatus() != MembershipStatus.PENDING) {
            throw new BusinessLogicException(com.chatbot.shared.exceptions.ErrorCode.INVALID_JOIN_REQUEST, "Invalid join request");
        }
        return request;
    }

    private MemberResponse toResponse(TenantJoinRequest request) {
        User user = userRepo.findById(request.getUserId()).orElse(null);
        return membershipMapper.toJoinRequestResponse(request, user);
    }

}
