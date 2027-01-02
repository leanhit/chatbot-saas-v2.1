package com.chatbot.core.membership.adapter;

import com.chatbot.core.membership.model.MembershipStatus;
import com.chatbot.core.membership.model.TenantMember;
import com.chatbot.core.membership.model.TenantRole;
import com.chatbot.core.membership.event.MemberActivatedEvent;
import com.chatbot.core.membership.repository.TenantMemberRepository;
import com.chatbot.core.tenant.dto.TenantMembershipStatus;
import com.chatbot.core.tenant.model.Tenant;
import com.chatbot.core.tenant.repository.TenantRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TenantMembershipDataAdapterTest {

    @Mock private TenantMemberRepository tenantMemberRepository;
    @Mock private TenantRepository tenantRepository;
    @Mock private ApplicationEventPublisher eventPublisher;

    @InjectMocks
    private TenantMembershipDataAdapter adapter;

    @Test
    void createsActiveOwnerMembership() {
        Tenant tenant = new Tenant();
        tenant.setId(5L);
        when(tenantRepository.getReferenceById(5L)).thenReturn(tenant);

        adapter.createOwnerMembership(5L, 9L);

        ArgumentCaptor<TenantMember> memberCaptor = ArgumentCaptor.forClass(TenantMember.class);
        verify(tenantMemberRepository).save(memberCaptor.capture());
        TenantMember member = memberCaptor.getValue();
        assertSame(tenant, member.getTenant());
        assertEquals(9L, member.getUserId());
        assertEquals(TenantRole.OWNER, member.getRole());
        assertEquals(MembershipStatus.ACTIVE, member.getStatus());
    }

    @Test
    void publishesOwnerActivationEventWithOwnerRole() {
        adapter.publishOwnerActivated(5L, 9L, "owner@example.com", "Owner", "avatar.png");

        ArgumentCaptor<MemberActivatedEvent> eventCaptor =
                ArgumentCaptor.forClass(MemberActivatedEvent.class);
        verify(eventPublisher).publishEvent(eventCaptor.capture());
        MemberActivatedEvent event = eventCaptor.getValue();
        assertEquals(5L, event.getTenantId());
        assertEquals(9L, event.getUserId());
        assertEquals("owner@example.com", event.getUserEmail());
        assertEquals("Owner", event.getUserName());
        assertEquals("avatar.png", event.getUserAvatar());
        assertEquals(TenantRole.OWNER, event.getTenantRole());
    }

    @Test
    void mapsMembershipStatusesToTenantSearchStatuses() {
        Tenant pendingTenant = tenant(1L);
        Tenant activeTenant = tenant(2L);
        Tenant rejectedTenant = tenant(3L);
        when(tenantMemberRepository.findByUserIdAndTenantIdIn(7L, List.of(1L, 2L, 3L)))
                .thenReturn(List.of(
                        member(pendingTenant, MembershipStatus.PENDING),
                        member(activeTenant, MembershipStatus.ACTIVE),
                        member(rejectedTenant, MembershipStatus.REJECTED)));

        Map<Long, TenantMembershipStatus> statuses =
                adapter.findStatusesByUserIdAndTenantIds(7L, List.of(1L, 2L, 3L));

        assertEquals(Map.of(
                1L, TenantMembershipStatus.PENDING,
                2L, TenantMembershipStatus.APPROVED,
                3L, TenantMembershipStatus.NONE), statuses);
    }

    @Test
    void returnsActiveTenantsOrderedById() {
        Tenant firstTenant = tenant(1L);
        Tenant secondTenant = tenant(2L);
        when(tenantMemberRepository.findActiveTenantsOfUser(7L))
                .thenReturn(List.of(
                        member(secondTenant, MembershipStatus.ACTIVE),
                        member(firstTenant, MembershipStatus.ACTIVE)));

        assertEquals(List.of(firstTenant, secondTenant), adapter.findActiveTenantsByUserId(7L));
    }

    @Test
    void skipsMembershipQueryWhenTenantIdsAreEmpty() {
        assertEquals(Map.of(), adapter.findStatusesByUserIdAndTenantIds(7L, List.of()));
        verify(tenantMemberRepository, org.mockito.Mockito.never())
                .findByUserIdAndTenantIdIn(any(), any());
    }

    private Tenant tenant(Long id) {
        Tenant tenant = new Tenant();
        tenant.setId(id);
        return tenant;
    }

    private TenantMember member(Tenant tenant, MembershipStatus status) {
        return TenantMember.builder()
                .tenant(tenant)
                .userId(7L)
                .status(status)
                .build();
    }
}
