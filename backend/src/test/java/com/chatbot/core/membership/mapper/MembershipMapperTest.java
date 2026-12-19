package com.chatbot.core.membership.mapper;

import com.chatbot.core.membership.dto.MemberResponse;
import com.chatbot.core.membership.model.MembershipStatus;
import com.chatbot.core.membership.model.TenantJoinRequest;
import com.chatbot.core.membership.model.TenantMember;
import com.chatbot.core.membership.model.TenantRole;
import com.chatbot.core.membership.dto.TenantPendingResponse;
import com.chatbot.core.tenant.model.Tenant;
import com.chatbot.core.tenant.model.TenantStatus;
import com.chatbot.core.tenant.model.TenantVisibility;
import com.chatbot.core.user.model.User;
import com.chatbot.core.user.profile.UserProfile;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class MembershipMapperTest {

    private final MembershipMapper mapper = new MembershipMapper();

    @Test
    void mapsPendingJoinRequestAndPreservesTenantFields() {
        LocalDateTime requestedAt = LocalDateTime.of(2026, 12, 17, 11, 0);
        Tenant tenant = Tenant.builder()
                .tenantKey("acme-key")
                .name("Acme")
                .status(TenantStatus.ACTIVE)
                .visibility(TenantVisibility.PRIVATE)
                .build();
        TenantJoinRequest request = TenantJoinRequest.builder()
                .id(12L)
                .tenant(tenant)
                .userId(22L)
                .status(MembershipStatus.PENDING)
                .build();
        request.setCreatedAt(requestedAt);

        TenantPendingResponse response = mapper.toPendingResponse(request);

        assertEquals(12L, response.id());
        assertEquals("acme-key", response.tenantKey());
        assertEquals("Acme", response.name());
        assertEquals(TenantStatus.ACTIVE, response.status());
        assertEquals(TenantVisibility.PRIVATE, response.visibility());
        assertEquals(requestedAt, response.requestedAt());
        assertNull(response.logoUrl());
        assertNull(mapper.toPendingResponse(null));
    }

    @Test
    void mapsMemberProfileAndUsesCreatedAtWhenJoinedAtIsMissing() {
        LocalDateTime createdAt = LocalDateTime.of(2026, 12, 17, 9, 0);
        User user = User.builder()
                .id(20L)
                .email("member@example.test")
                .profile(UserProfile.builder()
                        .fullName("Member")
                        .avatar("avatar.png")
                        .build())
                .build();
        TenantMember member = TenantMember.builder()
                .id(10L)
                .userId(20L)
                .role(TenantRole.MEMBER)
                .status(MembershipStatus.ACTIVE)
                .build();
        member.setCreatedAt(createdAt);

        MemberResponse response = mapper.toMemberResponse(member, user);

        assertEquals(10L, response.id());
        assertEquals(20L, response.userId());
        assertEquals("member@example.test", response.email());
        assertEquals("Member", response.name());
        assertEquals("avatar.png", response.avatar());
        assertEquals(TenantRole.MEMBER, response.role());
        assertEquals(MembershipStatus.ACTIVE, response.status());
        assertEquals(createdAt, response.joinedAt());
        assertNull(response.requestedAt());
    }

    @Test
    void mapsJoinRequestTimestampAndKeepsMissingUserFieldsNull() {
        LocalDateTime createdAt = LocalDateTime.of(2026, 12, 17, 10, 0);
        TenantJoinRequest request = TenantJoinRequest.builder()
                .id(11L)
                .userId(21L)
                .status(MembershipStatus.PENDING)
                .build();
        request.setCreatedAt(createdAt);

        MemberResponse response = mapper.toJoinRequestResponse(request, null);

        assertEquals(11L, response.id());
        assertEquals(21L, response.userId());
        assertEquals(MembershipStatus.PENDING, response.status());
        assertEquals(createdAt, response.requestedAt());
        assertNull(response.email());
        assertNull(response.name());
        assertNull(response.avatar());
        assertNull(response.role());
        assertNull(response.joinedAt());
    }
}
