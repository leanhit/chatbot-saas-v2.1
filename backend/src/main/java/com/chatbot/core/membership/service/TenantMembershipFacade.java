package com.chatbot.core.membership.service;

import com.chatbot.core.user.model.User;
import com.chatbot.core.membership.dto.*;
import com.chatbot.core.membership.model.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

@Service
@RequiredArgsConstructor
public class TenantMembershipFacade {

    private final TenantMemberService memberService;
    private final TenantJoinRequestService joinService;
    private final TenantSelfService selfService;
    private final TenantInvitationService invitationService;

    /* ================= MEMBERS ================= */

    public Page<MemberResponse> listMembers(Long tenantId, Pageable p) {
        return memberService.listMembers(tenantId, p);
    }

    public MemberResponse getMember(Long tenantId, Long userId) {
        return memberService.getMember(tenantId, userId);
    }

    public boolean isActiveMember(Long tenantId, Long userId) {
        return memberService.isActiveMember(tenantId, userId);
    }

    /** ✅ SPEC: members/me */
    public MemberResponse myMember(Long tenantId) {
        return memberService.getMyMember(tenantId);
    }

    public void updateRole(Long tenantId, Long userId, TenantRole role) {
        memberService.updateRole(tenantId, userId, role);
    }

    public void removeMember(Long tenantId, Long userId) {
        memberService.removeMember(tenantId, userId);
    }

    /* ================= JOIN ================= */

    public void requestJoin(Long tenantId, User user) {
        joinService.requestToJoin(tenantId, user);
    }

    public List<MemberResponse> pending(Long tenantId) {
        return joinService.getPendingRequests(tenantId);
    }

    public void updateJoinRequest(Long tenantId, Long requestId, MembershipStatus status) {
        joinService.updateStatus(tenantId, requestId, status);
    }

    public void cancelJoinRequest(Long requestId, Long userId, String userEmail) {
        joinService.cancelUserRequest(requestId, userId, userEmail);
    }

    /* ================= SELF ================= */

    public List<TenantPendingResponse> myPending(User user) {
        return selfService.getMyPending(user);
    }

    public void leave(Long tenantId, User user) {
        selfService.leaveTenant(tenantId, user);
    }
    
    /**
     * Lấy danh sách lời mời đang chờ xử lý của user
     */
    public List<InvitationResponse> getMyInvitations(User user) {
        return invitationService.getMyPendingInvitations(user);
    }

    /**
     * Chấp nhận lời mời
     */
    public void acceptInvitation(String token, User user) {
        invitationService.acceptInvitation(token, user);
    }

    /**
     * Từ chối lời mời
     */
    public void rejectInvitation(String token, User user) {
        invitationService.rejectInvitation(token, user);
    }

    /**
     * Lấy danh sách lời mời của tenant
     */
    public List<InvitationResponse> getInvitations(Long tenantId) {
        return invitationService.listInvitations(tenantId);
    }

    /**
     * Revoke invitation for tenant
     */
    public void revokeInvitation(Long tenantId, Long invitationId) {
        invitationService.revokeInvitation(tenantId, invitationId);
    }

    /**
     * Create invitation for tenant
     */
    public void createInvitation(Long tenantId, String email, String role, User admin) {
        InviteMemberRequest request = InviteMemberRequest.builder()
                .email(email)
                .role(TenantRole.valueOf(role))
                .build();
        invitationService.inviteMember(tenantId, request, admin);
    }

    /**
     * Bulk invite members.
     */
    public List<com.chatbot.core.membership.dto.BulkInviteResult> bulkInviteUsers(String tenantKey, List<com.chatbot.core.membership.dto.BulkInvitationRequest.Invitation> invitations) {
        return invitationService.bulkInviteUsers(tenantKey, invitations);
    }

    /**
     * Convert tenantKey to tenantId
     */
    public Long getTenantIdByKey(String tenantKey) {
        return memberService.getTenantIdByKey(tenantKey);
    }
}
