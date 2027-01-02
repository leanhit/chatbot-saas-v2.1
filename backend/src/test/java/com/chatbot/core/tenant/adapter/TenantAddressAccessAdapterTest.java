package com.chatbot.core.tenant.adapter;

import com.chatbot.core.tenant.guard.TenantAccessGuard;
import com.chatbot.core.tenant.guard.TenantPermissionValidator;
import com.chatbot.core.tenant.model.Tenant;
import com.chatbot.core.tenant.repository.TenantRepository;
import com.chatbot.core.user.model.User;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;

class TenantAddressAccessAdapterTest {

    private final TenantRepository tenantRepository = mock(TenantRepository.class);
    private final TenantPermissionValidator permissionValidator = mock(TenantPermissionValidator.class);
    private final TenantAccessGuard tenantAccessGuard = mock(TenantAccessGuard.class);
    private final TenantAddressAccessAdapter adapter = new TenantAddressAccessAdapter(
            tenantRepository, permissionValidator, tenantAccessGuard);

    @Test
    void findsTenantIdByKey() {
        when(tenantRepository.findByTenantKey("tenant-one"))
                .thenReturn(Optional.of(Tenant.builder().id(17L).tenantKey("tenant-one").build()));

        assertEquals(Optional.of(17L), adapter.findTenantIdByKey("tenant-one"));
    }

    @Test
    void returnsCurrentUserIdThroughTenantPermissionValidator() {
        when(permissionValidator.getCurrentUser()).thenReturn(
                User.builder().id(23L).email("user@example.com").build());

        assertEquals(23L, adapter.getCurrentUserId());
    }

    @Test
    void keepsTenantAddressReadPermissionPolicy() {
        when(permissionValidator.getCurrentUserEmail()).thenReturn("member@example.com");

        adapter.requireTenantRead(17L);

        verify(tenantAccessGuard).requireActiveMember(17L, "member@example.com", "ADDRESS_READ");
    }

    @Test
    void keepsTenantAddressWritePermissionPolicy() {
        when(permissionValidator.getCurrentUserEmail()).thenReturn("owner@example.com");

        adapter.requireTenantWrite(17L);

        verify(tenantAccessGuard).requireOwnerOrEditor(17L, "owner@example.com", "ADDRESS_WRITE");
    }
}
