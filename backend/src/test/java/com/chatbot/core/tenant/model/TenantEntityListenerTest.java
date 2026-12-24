package com.chatbot.core.tenant.model;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.context.ApplicationContext;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.List;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class TenantEntityListenerTest {

    @AfterEach
    void clearSynchronization() {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test
    void evictsTenantKeyInfoAfterCommit() {
        ApplicationContext applicationContext = mock(ApplicationContext.class);
        CacheManager cacheManager = mock(CacheManager.class);
        Cache tenants = mock(Cache.class);
        Cache keyToId = mock(Cache.class);
        Cache keyInfo = mock(Cache.class);
        when(applicationContext.getBean(CacheManager.class)).thenReturn(cacheManager);
        when(cacheManager.getCache("tenants")).thenReturn(tenants);
        when(cacheManager.getCache("tenant-key-to-id")).thenReturn(keyToId);
        when(cacheManager.getCache("tenant-key-info")).thenReturn(keyInfo);

        TenantEntityListener listener = new TenantEntityListener();
        listener.setApplicationContext(applicationContext);
        Tenant tenant = Tenant.builder().id(7L).tenantKey("tenant-key").build();

        TransactionSynchronizationManager.initSynchronization();
        listener.onTenantChange(tenant);
        verify(keyInfo, never()).evict("tenant-key");

        List<TransactionSynchronization> synchronizations =
                TransactionSynchronizationManager.getSynchronizations();
        synchronizations.get(0).afterCommit();

        verify(tenants).evict(7L);
        verify(keyToId).evict("tenant-key");
        verify(keyInfo).evict("tenant-key");
    }
}
