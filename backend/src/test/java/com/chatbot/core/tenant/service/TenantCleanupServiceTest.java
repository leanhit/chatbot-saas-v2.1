package com.chatbot.core.tenant.service;

import com.chatbot.core.tenant.model.Tenant;
import com.chatbot.core.tenant.port.TenantMessageDataPort;
import com.chatbot.core.tenant.port.TenantMembershipCleanupPort;
import com.chatbot.core.tenant.profile.repository.TenantProfileRepository;
import com.chatbot.core.tenant.professional.repository.TenantProfessionalRepository;
import com.chatbot.core.tenant.repository.TenantRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TenantCleanupServiceTest {

    @Mock private TenantProfileRepository tenantProfileRepository;
    @Mock private TenantProfessionalRepository tenantProfessionalRepository;
    @Mock private TenantRepository tenantRepository;
    @Mock private TenantMessageDataPort tenantMessageDataPort;
    @Mock private TenantMembershipCleanupPort tenantMembershipCleanupPort;

    @InjectMocks
    private TenantCleanupService service;

    @Test
    void cleanupTenantDataDeletesOperationalRepositoriesOnly() {
        service.cleanupTenantData(1L);

        verify(tenantMessageDataPort).cleanupTenantData(1L);
        verify(tenantMembershipCleanupPort).cleanupTenantMembershipData(1L);
        verify(tenantProfileRepository).deleteByTenantId(1L);
        verify(tenantProfessionalRepository).deleteByTenantId(1L);
    }

    @Test
    void cleanupPropagatesWhenMessageDataCleanupFails() {
        doThrow(new RuntimeException("db error")).when(tenantMessageDataPort).cleanupTenantData(1L);

        assertThrows(RuntimeException.class, () -> service.cleanupTenantData(1L));
        verifyNoInteractions(tenantMembershipCleanupPort);
    }

    @Test
    void scheduledCleanupDoesNothingWhenNoDeletedTenants() {
        when(tenantRepository.findDeletedTenantsOlderThan(any())).thenReturn(List.of());

        service.scheduledCleanup();

        verify(tenantMessageDataPort, never()).cleanupTenantData(any());
        verify(tenantMembershipCleanupPort, never()).cleanupTenantMembershipData(any());
    }

    @Test
    void scheduledCleanupProcessesEachDeletedTenant() {
        Tenant t1 = new Tenant(); t1.setId(10L);
        Tenant t2 = new Tenant(); t2.setId(20L);
        when(tenantRepository.findDeletedTenantsOlderThan(any())).thenReturn(List.of(t1, t2));

        service.scheduledCleanup();

        verify(tenantMessageDataPort).cleanupTenantData(10L);
        verify(tenantMessageDataPort).cleanupTenantData(20L);
        verify(tenantMembershipCleanupPort).cleanupTenantMembershipData(10L);
        verify(tenantMembershipCleanupPort).cleanupTenantMembershipData(20L);
        verify(tenantRepository).save(t1);
        verify(tenantRepository).save(t2);
    }

    @Test
    void scheduledCleanupContinuesWhenTenantCleanupFails() {
        Tenant t1 = new Tenant(); t1.setId(10L);
        Tenant t2 = new Tenant(); t2.setId(20L);
        when(tenantRepository.findDeletedTenantsOlderThan(any())).thenReturn(List.of(t1, t2));
        // Fail tenant 10's message cleanup; tenant 20 must still be processed.
        doThrow(new RuntimeException("fail")).when(tenantMessageDataPort).cleanupTenantData(10L);

        assertDoesNotThrow(() -> service.scheduledCleanup());

        // tenant 20 still processed
        verify(tenantMessageDataPort).cleanupTenantData(20L);
        verify(tenantMembershipCleanupPort).cleanupTenantMembershipData(20L);
    }

    @Test
    void scheduledCleanupPropagatesRepositoryLookupFailure() {
        when(tenantRepository.findDeletedTenantsOlderThan(any()))
            .thenThrow(new RuntimeException("query failed"));

        assertThrows(RuntimeException.class, () -> service.scheduledCleanup());
    }
}
