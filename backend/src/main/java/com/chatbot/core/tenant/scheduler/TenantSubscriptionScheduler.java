package com.chatbot.core.tenant.scheduler;

import com.chatbot.core.tenant.model.Tenant;
import com.chatbot.core.tenant.repository.TenantRepository;
import com.chatbot.core.tenant.service.TenantPackageService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;
import com.chatbot.shared.utils.DateUtils;

/**
 * Scheduler for automatic handling of expired tenant packages
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class TenantSubscriptionScheduler {

    private final TenantRepository tenantRepository;
    private final TenantPackageService tenantPackageService;

    @Value("${tenant.default.package:free}")
    private String defaultPackageId;

    /**
     * Periodically check and downgrade expired tenant subscriptions to 'free' package.
     * Runs every hour at the start of the hour.
     * Each tenant downgrade runs through a separate transactional service call.
     */
    @Scheduled(cron = "0 0 * * * *")
    @SchedulerLock(name = "TenantSubscriptionScheduler_downgradeExpiredTenants", lockAtMostFor = "65m", lockAtLeastFor = "55m")
    public void downgradeExpiredTenants() {
        log.info("⏰ [TenantSubscriptionScheduler] Checking for expired tenant subscriptions...");
        try {
            LocalDateTime now = DateUtils.nowUtcLocalDateTime();
            List<Tenant> expiredTenants = tenantRepository.findExpiredTenants(now);

            if (expiredTenants.isEmpty()) {
                log.debug("[TenantSubscriptionScheduler] No expired subscriptions found.");
                return;
            }

            log.info("[TenantSubscriptionScheduler] Found {} expired subscriptions to process.", expiredTenants.size());
            for (Tenant tenant : expiredTenants) {
                try {
                    log.warn("🚨 [TenantSubscriptionScheduler] Tenant '{}' (ID: {}, Key: {}) has expired (Expiry: {}). Downgrading to free package.",
                            tenant.getName(), tenant.getId(), tenant.getTenantKey(), tenant.getExpiresAt());
                    
                    tenantPackageService.downgradeExpiredTenantPackage(
                            tenant.getId(), defaultPackageId);
                } catch (Exception e) {
                    log.error("❌ [TenantSubscriptionScheduler] Failed to downgrade tenant ID {}: {}", tenant.getId(), e.getMessage(), e);
                }
            }
        } catch (Exception e) {
            log.error("❌ [TenantSubscriptionScheduler] Error scanning expired subscriptions: {}", e.getMessage(), e);
        }
    }
}
