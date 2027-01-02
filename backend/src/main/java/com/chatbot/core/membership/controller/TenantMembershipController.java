package com.chatbot.core.membership.controller;

import com.chatbot.core.membership.dto.BulkInviteResult;
import com.chatbot.core.membership.dto.BulkInvitationRequest;
import com.chatbot.core.membership.dto.InviteMemberRequest;
import com.chatbot.core.membership.dto.InvitationResponse;
import com.chatbot.core.membership.dto.MemberResponse;
import com.chatbot.core.membership.dto.TransferOwnershipRequest;
import com.chatbot.core.membership.dto.UpdateJoinRequest;
import com.chatbot.core.membership.dto.UpdateMemberRoleRequest;
import com.chatbot.core.membership.service.TenantMemberService;
import com.chatbot.core.membership.service.TenantMembershipFacade;
import com.chatbot.core.tenant.guard.TenantPermissionValidator;
import com.chatbot.core.user.model.User;
import com.chatbot.shared.dto.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import java.util.List;

@RestController
@RequestMapping("/api/tenants")
@RequiredArgsConstructor
@Tag(name = "Tenant Management", description = "Multi-tenant operations and management")
public class TenantMembershipController {

    private final TenantMembershipFacade tenantMembershipFacade;
    private final TenantPermissionValidator permissionValidator;
    private final TenantMemberService tenantMemberService;

    @GetMapping("/key/{tenantKey}/members")
    public Page<MemberResponse> getTenantMembers(
            @PathVariable String tenantKey, Pageable pageable) {
        Long tenantId = tenantMembershipFacade.getTenantIdByKey(tenantKey);
        return tenantMembershipFacade.listMembers(tenantId, pageable);
    }

    @GetMapping("/key/{tenantKey}/members/join-requests")
    public List<MemberResponse> getJoinRequests(@PathVariable String tenantKey) {
        Long tenantId = tenantMembershipFacade.getTenantIdByKey(tenantKey);
        return tenantMembershipFacade.pending(tenantId);
    }

    @PostMapping("/key/{tenantKey}/members/join-requests")
    public void requestJoinByTenantKey(@PathVariable String tenantKey) {
        Long tenantId = tenantMembershipFacade.getTenantIdByKey(tenantKey);
        User user = permissionValidator.getCurrentUser();
        tenantMembershipFacade.requestJoin(tenantId, user);
    }

    @PostMapping("/key/{tenantKey}/invitations")
    public void createInvitation(
            @PathVariable String tenantKey,
            @Valid @RequestBody InviteMemberRequest inviteData) {
        Long tenantId = tenantMembershipFacade.getTenantIdByKey(tenantKey);
        User user = permissionValidator.getCurrentUser();
        tenantMembershipFacade.createInvitation(
                tenantId, inviteData.email(), inviteData.role().name(), user);
    }

    @GetMapping("/key/{tenantKey}/invitations")
    public List<InvitationResponse> getInvitations(@PathVariable String tenantKey) {
        Long tenantId = tenantMembershipFacade.getTenantIdByKey(tenantKey);
        return tenantMembershipFacade.getInvitations(tenantId);
    }

    @DeleteMapping("/key/{tenantKey}/invitations/{invitationId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void revokeInvitation(
            @PathVariable String tenantKey, @PathVariable Long invitationId) {
        Long tenantId = tenantMembershipFacade.getTenantIdByKey(tenantKey);
        tenantMembershipFacade.revokeInvitation(tenantId, invitationId);
    }

    @GetMapping("/key/{tenantKey}/members/{userId}")
    public MemberResponse getMember(
            @PathVariable String tenantKey, @PathVariable Long userId) {
        Long tenantId = tenantMembershipFacade.getTenantIdByKey(tenantKey);
        return tenantMembershipFacade.getMember(tenantId, userId);
    }

    @GetMapping("/key/{tenantKey}/members/me")
    public MemberResponse getMyMember(@PathVariable String tenantKey) {
        Long tenantId = tenantMembershipFacade.getTenantIdByKey(tenantKey);
        return tenantMembershipFacade.myMember(tenantId);
    }

    @DeleteMapping("/key/{tenantKey}/members/me")
    public void leaveTenant(@PathVariable String tenantKey) {
        Long tenantId = tenantMembershipFacade.getTenantIdByKey(tenantKey);
        User user = permissionValidator.getCurrentUser();
        tenantMembershipFacade.leave(tenantId, user);
    }

    @DeleteMapping("/key/{tenantKey}/members/join-requests/{requestId}")
    public void cancelJoinRequest(
            @PathVariable String tenantKey, @PathVariable Long requestId) {
        User user = permissionValidator.getCurrentUser();
        tenantMembershipFacade.cancelJoinRequest(requestId, user.getId(), user.getEmail());
    }

    @PutMapping("/key/{tenantKey}/members/{userId}/role")
    public void updateMemberRole(
            @PathVariable String tenantKey,
            @PathVariable Long userId,
            @Valid @RequestBody UpdateMemberRoleRequest request) {
        Long tenantId = tenantMembershipFacade.getTenantIdByKey(tenantKey);
        tenantMembershipFacade.updateRole(tenantId, userId, request.role());
    }

    @DeleteMapping("/key/{tenantKey}/members/{userId}")
    public void removeMember(@PathVariable String tenantKey, @PathVariable Long userId) {
        Long tenantId = tenantMembershipFacade.getTenantIdByKey(tenantKey);
        tenantMembershipFacade.removeMember(tenantId, userId);
    }

    @PatchMapping("/key/{tenantKey}/members/join-requests/{requestId}")
    public void updateJoinRequest(
            @PathVariable String tenantKey,
            @PathVariable Long requestId,
            @Valid @RequestBody UpdateJoinRequest request) {
        Long tenantId = tenantMembershipFacade.getTenantIdByKey(tenantKey);
        tenantMembershipFacade.updateJoinRequest(tenantId, requestId, request.status());
    }

    @PostMapping("/key/{tenantKey}/invitations/bulk")
    @Operation(summary = "Bulk invite users", description = "Send multiple invitations to users for a tenant")
    public ResponseEntity<ApiResponse<List<BulkInviteResult>>> bulkInvite(
            @PathVariable String tenantKey,
            @Valid @RequestBody BulkInvitationRequest request) {
        List<BulkInviteResult> results =
                tenantMembershipFacade.bulkInviteUsers(tenantKey, request.invitations());
        return ResponseEntity.ok(ApiResponse.success(results));
    }

    @PostMapping("/key/{tenantKey}/transfer-ownership")
    @Operation(summary = "Transfer ownership", description = "Transfer ownership from current owner to another member")
    public ResponseEntity<Void> transferOwnership(
            @PathVariable String tenantKey,
            @Valid @RequestBody TransferOwnershipRequest request) {
        Long tenantId = tenantMembershipFacade.getTenantIdByKey(tenantKey);
        tenantMemberService.transferOwnership(tenantId, request.newOwnerId());
        return ResponseEntity.ok().build();
    }
}
