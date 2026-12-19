package com.chatbot.core.membership.mapper;

import com.chatbot.core.membership.dto.MemberResponse;
import com.chatbot.core.membership.dto.InvitationResponse;
import com.chatbot.core.membership.dto.TenantPendingResponse;
import com.chatbot.core.membership.model.TenantInvitation;
import com.chatbot.core.membership.model.TenantJoinRequest;
import com.chatbot.core.membership.model.TenantMember;
import com.chatbot.core.user.model.User;
import org.springframework.stereotype.Component;

@Component
public class MembershipMapper {

    public TenantPendingResponse toPendingResponse(TenantJoinRequest request) {
        if (request == null) return null;
        if (request.getTenant() == null) {
            return TenantPendingResponse.builder()
                    .id(request.getId())
                    .requestedAt(request.getCreatedAt())
                    .build();
        }
        return TenantPendingResponse.builder()
                .id(request.getId())
                .tenantKey(request.getTenant().getTenantKey())
                .name(request.getTenant().getName())
                .status(request.getTenant().getStatus())
                .visibility(request.getTenant().getVisibility())
                .requestedAt(request.getCreatedAt())
                .logoUrl(request.getTenant().getProfile() != null
                        ? request.getTenant().getProfile().getLogoUrl()
                        : null)
                .build();
    }

    public MemberResponse toMemberResponse(TenantMember member, User user) {
        return MemberResponse.builder()
                .id(member.getId())
                .userId(member.getUserId())
                .email(user == null ? null : user.getEmail())
                .name(getName(user))
                .avatar(getAvatar(user))
                .role(member.getRole())
                .status(member.getStatus())
                .joinedAt(member.getJoinedAt() != null ? member.getJoinedAt() : member.getCreatedAt())
                .build();
    }

    public MemberResponse toJoinRequestResponse(TenantJoinRequest request, User user) {
        return MemberResponse.builder()
                .id(request.getId())
                .userId(request.getUserId())
                .email(user == null ? null : user.getEmail())
                .name(getName(user))
                .avatar(getAvatar(user))
                .status(request.getStatus())
                .requestedAt(request.getCreatedAt())
                .build();
    }

    public InvitationResponse toInvitationResponse(TenantInvitation invitation, User invitedBy) {
        String tenantName = invitation.getTenant() == null ? null : invitation.getTenant().getName();
        return InvitationResponse.builder()
                .id(invitation.getId())
                .name(tenantName)
                .tenantName(tenantName)
                .tenantKey(invitation.getTenant() == null ? null : invitation.getTenant().getTenantKey())
                .email(invitation.getEmail())
                .role(invitation.getRole())
                .status(invitation.getStatus())
                .createdAt(invitation.getCreatedAt())
                .expiresAt(invitation.getExpiresAt())
                .invitedByName(getInvitedByName(invitedBy))
                .token(invitation.getToken())
                .build();
    }

    private String getInvitedByName(User user) {
        if (user == null) {
            return null;
        }
        return user.getProfile() != null
                ? user.getProfile().getFullName()
                : user.getEmail();
    }

    private String getName(User user) {
        return user != null && user.getProfile() != null
                ? user.getProfile().getFullName()
                : null;
    }

    private String getAvatar(User user) {
        return user != null && user.getProfile() != null
                ? user.getProfile().getAvatar()
                : null;
    }
}
