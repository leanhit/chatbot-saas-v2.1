package com.chatbot.core.tenant.adapter;

import com.chatbot.core.tenant.model.Tenant;
import com.chatbot.core.tenant.repository.TenantRepository;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class PennyTenantDirectoryAdapterTest {

    @Test
    void mapsTenantKeysAndIdsWithoutExposingTenantEntity() {
        TenantRepository tenantRepository = mock(TenantRepository.class);
        PennyTenantDirectoryAdapter adapter = new PennyTenantDirectoryAdapter(tenantRepository);
        Tenant tenant = new Tenant();
        tenant.setId(4L);
        tenant.setTenantKey("tenant-four");
        when(tenantRepository.findById(4L)).thenReturn(Optional.of(tenant));
        when(tenantRepository.findByTenantKey("tenant-four")).thenReturn(Optional.of(tenant));

        assertEquals(Optional.of("tenant-four"), adapter.findTenantKeyById(4L));
        assertEquals(Optional.of(4L), adapter.findTenantIdByKey("tenant-four"));
    }
}
