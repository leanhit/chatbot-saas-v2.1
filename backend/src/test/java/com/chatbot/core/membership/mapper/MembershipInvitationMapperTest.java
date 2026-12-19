package com.chatbot.core.membership.mapper;

import com.chatbot.core.membership.dto.InvitationResponse;
import com.chatbot.core.membership.model.InvitationStatus;
import com.chatbot.core.membership.model.TenantInvitation;
import com.chatbot.core.membership.model.TenantRole;
import com.chatbot.core.tenant.model.Tenant;
import com.chatbot.core.user.model.User;
import com.chatbot.core.user.profile.UserProfile;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class MembershipInvitationMapperTest {

    private final MembershipMapper mapper = new MembershipMapper();

    @Test
    void mapsInvitationAndUsesInviterEmailWhenProfileIsMissing() {
        LocalDateTime createdAt = LocalDateTime.of(2026, 12, 17, 9, 0);
        LocalDateTime expiresAt = createdAt.plusDays(7);
        Tenant tenant = Tenant.builder()
                .id(3L)
                .name("Acme")
                .tenantKey("acme-key")
                .build();
        TenantInvitation invitation = TenantInvitation.builder()
                .id(4L)
                .tenant(tenant)
                .email("invitee@example.test")
                .role(TenantRole.MEMBER)
                .status(InvitationStatus.PENDING)
                .token("invitation-token")
                .expiresAt(expiresAt)
                .build();
        invitation.setCreatedAt(createdAt);
        User inviter = User.builder().email("inviter@example.test").build();

        InvitationResponse response = mapper.toInvitationResponse(invitation, inviter);

        assertEquals(4L, response.id());
        assertEquals("Acme", response.name());
        assertEquals("Acme", response.tenantName());
        assertEquals("acme-key", response.tenantKey());
        assertEquals("invitee@example.test", response.email());
        assertEquals(TenantRole.MEMBER, response.role());
        assertEquals(InvitationStatus.PENDING, response.status());
        assertEquals(createdAt, response.createdAt());
        assertEquals(expiresAt, response.expiresAt());
        assertEquals("inviter@example.test", response.invitedByName());
        assertEquals("invitation-token", response.token());
    }

    @Test
    void leavesInviterNameNullWhenInviterIsMissing() {
        TenantInvitation invitation = TenantInvitation.builder()
                .email("invitee@example.test")
                .role(TenantRole.MEMBER)
                .status(InvitationStatus.PENDING)
                .build();

        InvitationResponse response = mapper.toInvitationResponse(invitation, null);

        assertNull(response.invitedByName());
    }
}
