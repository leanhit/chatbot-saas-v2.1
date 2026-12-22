package com.chatbot.core.tenant.service;

import com.chatbot.core.payment.plan.model.Package;
import com.chatbot.core.payment.plan.service.PackageService;
import com.chatbot.core.penny.repository.PennyBotRepository;
import com.chatbot.core.tenant.exception.BusinessLogicException;
import com.chatbot.core.tenant.repository.TenantRepository;
import com.chatbot.core.webchat.repository.WebWidgetConnectionRepository;
import com.chatbot.spokes.facebook.connection.repository.FacebookConnectionRepository;
import com.chatbot.spokes.marketplace.model.MarketplaceChannelAccount;
import com.chatbot.spokes.marketplace.repository.MarketplaceChannelAccountRepository;
import com.chatbot.spokes.social.model.SocialChannelAccount;
import com.chatbot.spokes.social.repository.SocialChannelAccountRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Slf4j
public class PackageLimitValidationService {
    
    private final TenantPackageService tenantPackageService;
    private final PackageService packageService;
    private final PennyBotRepository pennyBotRepository;
    private final TenantRepository tenantRepository;
    private final FacebookConnectionRepository facebookConnectionRepository;
    private final SocialChannelAccountRepository socialChannelAccountRepository;
    private final MarketplaceChannelAccountRepository marketplaceChannelAccountRepository;
    private final WebWidgetConnectionRepository webWidgetConnectionRepository;
    
    /**
     * Check if tenant can create more chatbots based on their Simple Payment package
     */
    @Transactional(value = "tenantTransactionManager", readOnly = true, rollbackFor = Exception.class)
    public boolean canCreateMoreChatbots(Long tenantId) {
        log.info("[STEP 1] Starting chatbot limit validation for tenant: {}", tenantId);
        
        // Get current package for tenant from Simple Payment System
        log.info("[STEP 2] Getting current package for tenant: {}", tenantId);
        Package currentPackage = tenantPackageService.getCurrentTenantPackage(tenantId);
        if (currentPackage == null) {
            log.warn("[STEP 2] Tenant {} has no package assigned", tenantId);
            return false;
        }
        
        log.info("[STEP 2] Found package: {} (ID: {}) with chatbot limit: {}", 
                currentPackage.getName(), currentPackage.getPackageId(), currentPackage.getChatbotLimit());
        
        // Get current chatbot count for this tenant (CORRECT: count actual chatbots)
        log.info("[STEP 3] Counting current active chatbots for tenant: {}", tenantId);
        Long currentChatbotCount = pennyBotRepository.countByTenantIdAndIsActiveTrue(tenantId);
        
        log.info("[STEP 3] Current chatbot count: {}, Package limit: {} for tenant: {}", 
                currentChatbotCount, currentPackage.getChatbotLimit(), tenantId);
        
        // Check if unlimited
        if (currentPackage.getChatbotLimit() == -1 || currentPackage.getChatbotLimit() >= Integer.MAX_VALUE) {
            log.info("[STEP 4] Tenant {} has unlimited chatbots package - ALLOWING creation", tenantId);
            return true;
        }
        
        // Check if can create more
        boolean canCreate = currentChatbotCount < currentPackage.getChatbotLimit();
        int remaining = currentPackage.getChatbotLimit() - currentChatbotCount.intValue();
        
        if (canCreate) {
            log.info("[STEP 4] Tenant {} CAN create more chatbots. Current: {}, Limit: {}, Remaining: {}", 
                    tenantId, currentChatbotCount, currentPackage.getChatbotLimit(), remaining);
        } else {
            log.warn("[STEP 4] Tenant {} CANNOT create more chatbots. Current: {}, Limit: {}, Remaining: {}", 
                    tenantId, currentChatbotCount, currentPackage.getChatbotLimit(), remaining);
        }
        
        return canCreate;
    }
    
    /**
     * Get remaining chatbot slots for tenant
     */
    @Transactional(value = "tenantTransactionManager", readOnly = true, rollbackFor = Exception.class)
    public int getRemainingChatbotSlots(Long tenantId) {
        Package currentPackage = tenantPackageService.getCurrentTenantPackage(tenantId);
        if (currentPackage == null) {
            return 0;
        }
        
        // If unlimited, return large number
        if (currentPackage.getChatbotLimit() == -1 || currentPackage.getChatbotLimit() >= Integer.MAX_VALUE) {
            return Integer.MAX_VALUE;
        }
        
        // Get current chatbot count (CORRECT: count actual chatbots)
        Long currentChatbotCount = pennyBotRepository.countByTenantIdAndIsActiveTrue(tenantId);
        int remaining = currentPackage.getChatbotLimit() - currentChatbotCount.intValue();
        
        return Math.max(0, remaining);
    }
    
    /**
     * Validate chatbot creation and throw exception if limit exceeded
     */
    @Transactional(value = "tenantTransactionManager", rollbackFor = Exception.class)
    public void validateChatbotCreation(Long tenantId) {
        log.info("[VALIDATION START] Starting chatbot creation validation for tenant: {}", tenantId);
        
        // Acquire pessimistic write lock to prevent TOCTOU
        tenantRepository.findByIdWithPessimisticWriteLock(tenantId)
            .orElseThrow(() -> new BusinessLogicException("Tenant not found: " + tenantId));
            
        // Get package and count once to avoid duplicate DB calls
        Package currentPackage = tenantPackageService.getCurrentTenantPackage(tenantId);
        if (currentPackage == null) {
            log.warn("[VALIDATION FAILED] Tenant {} has no package assigned", tenantId);
            throw new BusinessLogicException("No package assigned to tenant. Please contact support.");
        }
        
        Long currentChatbotCount = pennyBotRepository.countByTenantIdAndIsActiveTrue(tenantId);
        
        // Check if unlimited
        if (currentPackage.getChatbotLimit() == -1 || currentPackage.getChatbotLimit() >= Integer.MAX_VALUE) {
            log.info("[VALIDATION PASSED] Tenant {} has unlimited chatbots package", tenantId);
            return;
        }
        
        // Check if can create more
        boolean canCreate = currentChatbotCount < currentPackage.getChatbotLimit();
        int remaining = currentPackage.getChatbotLimit() - currentChatbotCount.intValue();
        
        if (!canCreate) {
            String message = String.format(
                "Chatbot limit exceeded! Your %s package allows %d chatbots. You currently have %d chatbots. Remaining: %d", 
                currentPackage.getName(), 
                currentPackage.getChatbotLimit(), 
                currentChatbotCount,
                Math.max(0, remaining)
            );
            log.error("[LIMIT EXCEEDED] Tenant {} - Package: {}, Limit: {}, Current: {}, Remaining: {}", 
                    tenantId, currentPackage.getName(), currentPackage.getChatbotLimit(), 
                    currentChatbotCount, Math.max(0, remaining));
            throw new BusinessLogicException(message);
        }
        
        log.info("[VALIDATION PASSED] Tenant {} can create more chatbots. Current: {}, Limit: {}, Remaining: {}", 
                tenantId, currentChatbotCount, currentPackage.getChatbotLimit(), remaining);
    }
    
    /**
     * Get chatbot limit information for tenant
     */
    @Transactional(value = "tenantTransactionManager", readOnly = true, rollbackFor = Exception.class)
    public ChatbotLimitInfo getChatbotLimitInfo(Long tenantId) {
        Package currentPackage = tenantPackageService.getCurrentTenantPackage(tenantId);
        if (currentPackage == null) {
            return ChatbotLimitInfo.builder()
                    .tenantId(tenantId)
                    .packageName("No Package")
                    .packageId("none")
                    .totalLimit(0)
                    .currentCount(0)
                    .remainingSlots(0)
                    .canCreateMore(false)
                    .isUnlimited(false)
                    .build();
        }
        
        // Get current chatbot count (CORRECT: count actual chatbots)
        Long currentChatbotCount = pennyBotRepository.countByTenantIdAndIsActiveTrue(tenantId);
        boolean isUnlimited = currentPackage.getChatbotLimit() == -1 || currentPackage.getChatbotLimit() >= Integer.MAX_VALUE;
        int remaining;
        
        if (isUnlimited) {
            remaining = Integer.MAX_VALUE;
        } else {
            remaining = currentPackage.getChatbotLimit() - currentChatbotCount.intValue();
        }
        
        return ChatbotLimitInfo.builder()
                .tenantId(tenantId)
                .packageName(currentPackage.getName())
                .packageId(currentPackage.getPackageId())
                .totalLimit(currentPackage.getChatbotLimit())
                .currentCount(currentChatbotCount.intValue())
                .remainingSlots(Math.max(0, remaining))
                .canCreateMore(isUnlimited || remaining > 0)
                .isUnlimited(isUnlimited)
                .build();
    }
    
    /**
     * Channel keys supported by the per-channel connection limit.
     */
    public static final java.util.List<String> LIMIT_CHANNELS = java.util.List.of(
            "FACEBOOK", "ZALO", "INSTAGRAM", "WEB", "SHOPEE", "LAZADA", "TIKTOK", "OTHER");

    /**
     * Count active connections for a single channel of a tenant.
     * Channel keys: FACEBOOK, ZALO, INSTAGRAM (social), WEB (widget),
     * SHOPEE/LAZADA/TIKTOK/OTHER (marketplace providers).
     */
    @Transactional(value = "tenantTransactionManager", readOnly = true, rollbackFor = Exception.class)
    public long countActiveChannelConnections(Long tenantId, String channel) {
        if (channel == null) {
            return 0;
        }
        return switch (channel.toUpperCase()) {
            case "FACEBOOK" -> facebookConnectionRepository.countByTenantIdAndIsActiveTrue(tenantId);
            case "ZALO", "INSTAGRAM" -> {
                try {
                    yield socialChannelAccountRepository.countByTenantIdAndChannelAndActiveTrue(
                            tenantId, SocialChannelAccount.Channel.valueOf(channel.toUpperCase()));
                } catch (IllegalArgumentException e) {
                    yield 0;
                }
            }
            case "WEB" -> webWidgetConnectionRepository.countByTenantIdAndIsActiveTrue(tenantId);
            case "SHOPEE", "LAZADA", "TIKTOK", "OTHER" -> {
                try {
                    yield marketplaceChannelAccountRepository.countByTenantIdAndProviderAndActiveTrue(
                            tenantId, MarketplaceChannelAccount.Provider.valueOf(channel.toUpperCase()));
                } catch (IllegalArgumentException e) {
                    yield 0;
                }
            }
            default -> 0;
        };
    }

    /**
     * Remaining connection slots for a single channel. Integer.MAX_VALUE when unlimited.
     */
    @Transactional(value = "tenantTransactionManager", readOnly = true, rollbackFor = Exception.class)
    public int getRemainingChannelConnectionSlots(Long tenantId, String channel) {
        Package currentPackage = tenantPackageService.getCurrentTenantPackage(tenantId);
        if (currentPackage == null) {
            return 0;
        }
        if (isUnlimited(currentPackage.getChannelLimit())) {
            return Integer.MAX_VALUE;
        }
        long current = countActiveChannelConnections(tenantId, channel);
        return (int) Math.max(0, currentPackage.getChannelLimit() - current);
    }

    /**
     * Validate that tenant can create one more connection on the given channel.
     * The package channel_limit applies PER CHANNEL (e.g. free = 1 Facebook + 1 Zalo + 1 Web).
     * Throws BusinessLogicException when the limit for that channel is reached.
     */
    @Transactional(value = "tenantTransactionManager", rollbackFor = Exception.class)
    public void validateChannelConnection(Long tenantId, String channel) {
        Package currentPackage = tenantPackageService.getCurrentTenantPackage(tenantId);
        if (currentPackage == null) {
            throw new BusinessLogicException("No package assigned to tenant. Please contact support.");
        }

        Integer channelLimit = currentPackage.getChannelLimit();
        if (isUnlimited(channelLimit)) {
            return;
        }

        long currentCount = countActiveChannelConnections(tenantId, channel);
        if (currentCount >= channelLimit) {
            String message = String.format(
                "Connection limit exceeded! Your %s package allows %d %s connection(s). You currently have %d active %s connection(s).",
                currentPackage.getName(), channelLimit, channel, currentCount, channel);
            log.warn("[CHANNEL LIMIT EXCEEDED] Tenant {} channel {} - Package: {}, Limit: {}, Current: {}",
                    tenantId, channel, currentPackage.getName(), channelLimit, currentCount);
            throw new BusinessLogicException(message);
        }

        log.info("[CHANNEL VALIDATION PASSED] Tenant {} channel {} can create connection. Current: {}, Limit: {}",
                tenantId, channel, currentCount, channelLimit);
    }

    /**
     * Get channel connection limit information for tenant.
     * Top-level fields describe the FACEBOOK channel (primary); `channels` map
     * contains per-channel usage for every supported channel.
     */
    @Transactional(value = "tenantTransactionManager", readOnly = true, rollbackFor = Exception.class)
    public ChannelConnectionLimitInfo getChannelConnectionLimitInfo(Long tenantId) {
        Package currentPackage = tenantPackageService.getCurrentTenantPackage(tenantId);
        if (currentPackage == null) {
            return ChannelConnectionLimitInfo.builder()
                    .tenantId(tenantId)
                    .packageName("No Package")
                    .packageId("none")
                    .totalLimit(0)
                    .currentCount(0)
                    .remainingSlots(0)
                    .canCreateMore(false)
                    .isUnlimited(false)
                    .channels(java.util.Map.of())
                    .build();
        }

        Integer limit = currentPackage.getChannelLimit();
        boolean unlimited = isUnlimited(limit);

        java.util.Map<String, ChannelSlotInfo> channels = new java.util.LinkedHashMap<>();
        for (String channel : LIMIT_CHANNELS) {
            long current = countActiveChannelConnections(tenantId, channel);
            int remaining = unlimited ? Integer.MAX_VALUE : (int) Math.max(0, limit - current);
            channels.put(channel, ChannelSlotInfo.builder()
                    .channel(channel)
                    .currentCount((int) current)
                    .totalLimit(unlimited ? -1 : limit)
                    .remainingSlots(remaining)
                    .canCreateMore(unlimited || remaining > 0)
                    .isUnlimited(unlimited)
                    .build());
        }

        ChannelSlotInfo facebook = channels.get("FACEBOOK");
        return ChannelConnectionLimitInfo.builder()
                .tenantId(tenantId)
                .packageName(currentPackage.getName())
                .packageId(currentPackage.getPackageId())
                .totalLimit(unlimited ? -1 : limit)
                .currentCount(facebook.getCurrentCount())
                .remainingSlots(facebook.getRemainingSlots())
                .canCreateMore(facebook.getCanCreateMore())
                .isUnlimited(unlimited)
                .channels(channels)
                .build();
    }

    private boolean isUnlimited(Integer limit) {
        return limit == null || limit == -1 || limit >= Integer.MAX_VALUE;
    }

    /**
     * DTO for chatbot limit information
     */
    @lombok.Data
    @lombok.Builder
    public static class ChatbotLimitInfo {
        private Long tenantId;
        private String packageName;
        private String packageId;
        private Integer totalLimit;
        private Integer currentCount;
        private Integer remainingSlots;
        private Boolean canCreateMore;
        private Boolean isUnlimited;
    }

    /**
     * DTO for channel connection limit information
     */
    @lombok.Data
    @lombok.Builder
    public static class ChannelConnectionLimitInfo {
        private Long tenantId;
        private String packageName;
        private String packageId;
        private Integer totalLimit;
        private Integer currentCount;
        private Integer remainingSlots;
        private Boolean canCreateMore;
        private Boolean isUnlimited;
        private java.util.Map<String, ChannelSlotInfo> channels;
    }

    /**
     * Per-channel connection slot information
     */
    @lombok.Data
    @lombok.Builder
    public static class ChannelSlotInfo {
        private String channel;
        private Integer currentCount;
        private Integer totalLimit;
        private Integer remainingSlots;
        private Boolean canCreateMore;
        private Boolean isUnlimited;
    }
}
