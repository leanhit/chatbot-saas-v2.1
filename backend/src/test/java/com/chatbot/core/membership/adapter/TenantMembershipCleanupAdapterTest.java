package com.chatbot.core.membership.adapter;

import com.chatbot.core.membership.repository.TenantInvitationRepository;
import com.chatbot.core.membership.repository.TenantJoinRequestRepository;
import com.chatbot.core.membership.repository.TenantMemberRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TenantMembershipCleanupAdapterTest {

    @Mock private TenantMemberRepository tenantMemberRepository;
    @Mock private TenantInvitationRepository tenantInvitationRepository;
    @Mock private TenantJoinRequestRepository tenantJoinRequestRepository;

    @InjectMocks
    private TenantMembershipCleanupAdapter adapter;

    @Test
    void cleanupDeletesMembershipRecordsInDependencyOrder() {
        adapter.cleanupTenantMembershipData(1L);

        InOrder order = inOrder(
                tenantMemberRepository, tenantInvitationRepository, tenantJoinRequestRepository);
        order.verify(tenantMemberRepository).deleteByTenantId(1L);
        order.verify(tenantInvitationRepository).deleteByTenantId(1L);
        order.verify(tenantJoinRequestRepository).deleteByTenantId(1L);
    }

    @Test
    void cleanupStopsAndPropagatesWhenMemberDeletionFails() {
        doThrow(new RuntimeException("membership database unavailable"))
                .when(tenantMemberRepository).deleteByTenantId(1L);

        assertThrows(RuntimeException.class, () -> adapter.cleanupTenantMembershipData(1L));

        verifyNoInteractions(tenantInvitationRepository, tenantJoinRequestRepository);
    }
}
