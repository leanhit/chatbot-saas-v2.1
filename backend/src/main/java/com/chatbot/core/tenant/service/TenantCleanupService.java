package com.chatbot.core.tenant.service;

import com.chatbot.core.message.store.repository.AgentRepository;
import com.chatbot.core.message.store.repository.AutoAssignConfigRepository;
import com.chatbot.core.message.store.repository.ConversationRepository;
import com.chatbot.core.message.store.repository.MessageRepository;
import com.chatbot.core.message.store.repository.RoutingRuleRepository;
import com.chatbot.core.message.store.repository.SLAConfigurationRepository;
import com.chatbot.core.membership.repository.TenantInvitationRepository;
import com.chatbot.core.membership.repository.TenantJoinRequestRepository;
import com.chatbot.core.membership.repository.TenantMemberRepository;
import com.chatbot.core.tenant.profile.repository.TenantProfileRepository;
import com.chatbot.core.tenant.professional.repository.TenantProfessionalRepository;
import com.chatbot.core.tenant.repository.TenantRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import com.chatbot.shared.utils.DateUtils;

/**
 * Service for cleaning up tenant-related data after soft delete
 * Implements cascade soft delete for all related entities
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class TenantCleanupService {

    private final TenantMemberRepository tenantMemberRepository;
    private final TenantProfileRepository tenantProfileRepository;
    private final TenantProfessionalRepository tenantProfessionalRepository;
    private final TenantInvitationRepository tenantInvitationRepository;
    private final TenantJoinRequestRepository tenantJoinRequestRepository;
    private final TenantRepository tenantRepository;
    private final ConversationRepository conversationRepository;
    private final MessageRepository messageRepository;
    private final AgentRepository agentRepository;
    private final RoutingRuleRepository routingRuleRepository;
    private final SLAConfigurationRepository slaConfigurationRepository;
    private final AutoAssignConfigRepository autoAssignConfigRepository;

    /**
     * Cleanup all related data for a deleted tenant
     * This should be called after tenant soft delete
     */
    public void cleanupTenantData(Long tenantId) {
        log.info("[TenantCleanupService] Starting cleanup for tenant: {}", tenantId);

        try {
            // Cleanup in order of dependency (child entities first)
            cleanupMessages(tenantId);
            cleanupConversations(tenantId);
            cleanupAgents(tenantId);
            cleanupRoutingRules(tenantId);
            cleanupSLAConfigurations(tenantId);
            cleanupAutoAssignConfig(tenantId);
            cleanupTenantMembers(tenantId);
            cleanupTenantInvitations(tenantId);
            cleanupTenantJoinRequests(tenantId);
            cleanupTenantProfile(tenantId);
            cleanupTenantProfessional(tenantId);

            log.info("[TenantCleanupService] Successfully cleaned up data for tenant: {}", tenantId);
        } catch (Exception e) {
            log.error("[TenantCleanupService] Error cleaning up data for tenant: {}", tenantId, e);
            throw e;
        }
    }

    /**
     * Scheduled job to clean up data for tenants deleted more than 30 days ago
     * Runs daily at 2 AM
     */
    @Scheduled(cron = "0 0 2 * * ?")
    @SchedulerLock(name = "TenantCleanupService_scheduledCleanup", lockAtMostFor = "1h", lockAtLeastFor = "50m")
    public void scheduledCleanup() {
        log.info("[TenantCleanupService] Starting scheduled cleanup for old deleted tenants");
        LocalDateTime cutoffDate = DateUtils.nowUtcLocalDateTime().minusDays(30);
        
        try {
            // Find all tenants deleted more than 30 days ago
            List<com.chatbot.core.tenant.model.Tenant> deletedTenants = 
                tenantRepository.findDeletedTenantsOlderThan(cutoffDate);
            
            if (deletedTenants.isEmpty()) {
                log.info("[TenantCleanupService] No tenants found for cleanup (deleted > 30 days ago)");
                return;
            }
            
            log.info("[TenantCleanupService] Found {} tenants for cleanup", deletedTenants.size());
            
            int successCount = 0;
            int failureCount = 0;
            
            for (com.chatbot.core.tenant.model.Tenant tenant : deletedTenants) {
                try {
                    log.info("[TenantCleanupService] Cleaning up tenant: {} (deleted at: {})", 
                            tenant.getId(), tenant.getUpdatedAt());
                    
                    // Perform full cleanup for this tenant
                    cleanupTenantData(tenant.getId());
                    tenant.setPurgedAt(DateUtils.nowUtcLocalDateTime());
                    tenantRepository.save(tenant);
                    
                    successCount++;
                    log.info("[TenantCleanupService] Successfully cleaned up tenant: {}", tenant.getId());
                    
                } catch (Exception e) {
                    failureCount++;
                    log.error("[TenantCleanupService] Failed to cleanup tenant: {}", tenant.getId(), e);
                    // Continue with next tenant even if one fails
                }
            }
            
            log.info("[TenantCleanupService] Scheduled cleanup completed - Success: {}, Failed: {}", 
                    successCount, failureCount);
                    
        } catch (Exception e) {
            log.error("[TenantCleanupService] Error during scheduled cleanup", e);
            throw e;
        }
    }

    private void cleanupMessages(Long tenantId) {
        log.info("[TenantCleanupService] Cleaning up messages for tenant: {}", tenantId);
        messageRepository.deleteByTenantId(tenantId);
    }

    private void cleanupConversations(Long tenantId) {
        log.info("[TenantCleanupService] Cleaning up conversations for tenant: {}", tenantId);
        conversationRepository.deleteByTenantId(tenantId);
    }

    private void cleanupAgents(Long tenantId) {
        log.info("[TenantCleanupService] Cleaning up agents for tenant: {}", tenantId);
        agentRepository.deleteByTenantId(tenantId);
    }

    private void cleanupRoutingRules(Long tenantId) {
        log.info("[TenantCleanupService] Cleaning up routing rules for tenant: {}", tenantId);
        routingRuleRepository.deleteByTenantId(tenantId);
    }

    private void cleanupSLAConfigurations(Long tenantId) {
        log.info("[TenantCleanupService] Cleaning up SLA configurations for tenant: {}", tenantId);
        slaConfigurationRepository.deleteByTenantId(tenantId);
    }

    private void cleanupAutoAssignConfig(Long tenantId) {
        log.info("[TenantCleanupService] Cleaning up auto-assign config for tenant: {}", tenantId);
        autoAssignConfigRepository.deleteByTenantId(tenantId);
    }

    private void cleanupTenantMembers(Long tenantId) {
        log.info("[TenantCleanupService] Cleaning up tenant members for tenant: {}", tenantId);
        tenantMemberRepository.deleteByTenantId(tenantId);
    }

    private void cleanupTenantInvitations(Long tenantId) {
        log.info("[TenantCleanupService] Cleaning up tenant invitations for tenant: {}", tenantId);
        tenantInvitationRepository.deleteByTenantId(tenantId);
    }

    private void cleanupTenantJoinRequests(Long tenantId) {
        log.info("[TenantCleanupService] Cleaning up tenant join requests for tenant: {}", tenantId);
        tenantJoinRequestRepository.deleteByTenantId(tenantId);
    }

    private void cleanupTenantProfile(Long tenantId) {
        log.info("[TenantCleanupService] Cleaning up tenant profile for tenant: {}", tenantId);
        tenantProfileRepository.deleteByTenantId(tenantId);
    }

    private void cleanupTenantProfessional(Long tenantId) {
        log.info("[TenantCleanupService] Cleaning up tenant professional for tenant: {}", tenantId);
        tenantProfessionalRepository.deleteByTenantId(tenantId);
    }
}
