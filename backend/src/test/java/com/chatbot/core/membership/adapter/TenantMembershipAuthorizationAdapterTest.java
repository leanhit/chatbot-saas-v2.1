package com.chatbot.core.membership.adapter;

import com.chatbot.core.membership.model.MembershipStatus;
import com.chatbot.core.membership.model.TenantMember;
import com.chatbot.core.membership.model.TenantRole;
import com.chatbot.core.membership.repository.TenantMemberRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TenantMembershipAuthorizationAdapterTest {

    @Mock private TenantMemberRepository tenantMemberRepository;

    @InjectMocks
    private TenantMembershipAuthorizationAdapter adapter;

    @Test
    void activeOwnerCanAssignNonOwnerRolesOnly() {
        TenantMember owner = new TenantMember();
        owner.setRole(TenantRole.OWNER);
        when(tenantMemberRepository.existsByTenantIdAndUserIdAndStatus(
                1L, 10L, MembershipStatus.ACTIVE)).thenReturn(true);
        when(tenantMemberRepository.findByTenantIdAndUserIdAndStatus(
                1L, 10L, MembershipStatus.ACTIVE)).thenReturn(Optional.of(owner));

        assertTrue(adapter.isActiveMember(1L, 10L));
        assertTrue(adapter.isOwner(1L, 10L));
        assertTrue(adapter.canAssignRole(1L, 10L, false));
        assertFalse(adapter.canAssignRole(1L, 10L, true));
    }

    @Test
    void editorCannotAssignRolesAndInactiveUserIsNotAuthorized() {
        TenantMember editor = new TenantMember();
        editor.setRole(TenantRole.EDITOR);
        when(tenantMemberRepository.findByTenantIdAndUserIdAndStatus(
                1L, 11L, MembershipStatus.ACTIVE)).thenReturn(Optional.of(editor));
        when(tenantMemberRepository.findByTenantIdAndUserIdAndStatus(
                1L, 12L, MembershipStatus.ACTIVE)).thenReturn(Optional.empty());
        when(tenantMemberRepository.hasAnyRole(
                1L, 11L, List.of(TenantRole.OWNER, TenantRole.EDITOR))).thenReturn(true);

        assertFalse(adapter.canAssignRole(1L, 11L, false));
        assertTrue(adapter.isOwnerOrEditor(1L, 11L));
        assertFalse(adapter.isOwner(1L, 12L));
        assertFalse(adapter.canAssignRole(1L, 12L, false));
    }
}
