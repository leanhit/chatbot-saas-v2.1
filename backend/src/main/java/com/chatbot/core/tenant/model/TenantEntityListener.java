package com.chatbot.core.tenant.model;

import jakarta.persistence.PostPersist;
import jakarta.persistence.PostRemove;
import jakarta.persistence.PostUpdate;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.context.ApplicationContext;
import org.springframework.context.ApplicationContextAware;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * JPA Entity Listener for the Tenant entity.
 * Automatically invalidates tenants and tenant-key-to-id caches when tenant data changes (e.g. package upgrades).
 */
@Component
@Slf4j
public class TenantEntityListener implements ApplicationContextAware {

    private static ApplicationContext context;

    @Override
    public void setApplicationContext(ApplicationContext applicationContext) {
        context = applicationContext;
    }

    @PostUpdate
    @PostPersist
    @PostRemove
    public void onTenantChange(Tenant tenant) {
        if (context == null) {
            return;
        }
        Runnable eviction = () -> evictTenantCaches(tenant);
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(
                    new TransactionSynchronization() {
                        @Override
                        public void afterCommit() {
                            eviction.run();
                        }
                    });
        } else {
            eviction.run();
        }
    }

    private void evictTenantCaches(Tenant tenant) {
        try {
            CacheManager cacheManager = context.getBean(CacheManager.class);
            evict(cacheManager.getCache("tenants"), tenant.getId());
            evict(cacheManager.getCache("tenant-key-to-id"), tenant.getTenantKey());
            evict(cacheManager.getCache("tenant-key-info"), tenant.getTenantKey());
        } catch (Exception e) {
            log.error("❌ [TenantEntityListener] Failed to evict tenant caches: {}", e.getMessage());
        }
    }

    private void evict(Cache cache, Object key) {
        if (cache != null && key != null) {
            cache.evict(key);
        }
    }
}
