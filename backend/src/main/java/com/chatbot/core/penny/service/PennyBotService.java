package com.chatbot.core.penny.service;

import com.chatbot.core.tenant.repository.TenantRepository;
import com.chatbot.core.tenant.model.Tenant;
import com.chatbot.core.membership.model.TenantMember;
import com.chatbot.core.membership.model.TenantRole;
import com.chatbot.core.membership.model.MembershipStatus;
import com.chatbot.core.membership.repository.TenantMemberRepository;
import com.chatbot.core.user.model.User;
import com.chatbot.core.user.repository.UserRepository;
import com.chatbot.core.penny.model.PennyBot;
import com.chatbot.core.penny.repository.PennyBotRepository;
import com.chatbot.core.penny.dto.PennyBotRequest;
import com.chatbot.core.penny.dto.PennyBotResponse;
import com.chatbot.shared.exceptions.ResourceNotFoundException;
import com.chatbot.core.kernel.tenant.TenantContext;
import com.chatbot.core.kernel.tenant.TenantAccessGuard;
import com.chatbot.core.tenant.service.PackageLimitValidationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Service for managing Penny Bots
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class PennyBotService {

    private final PennyBotRepository pennyBotRepository;
    private final TenantRepository tenantRepository;
    private final UserRepository userRepository;
    private final TenantMemberRepository tenantMemberRepository;
    private final PackageLimitValidationService limitValidationService;
    private final TenantAccessGuard tenantAccessGuard;

    /**
     * Convert tenantId to tenantKey using database lookup with caching
     */
    @Cacheable(value = "tenant-id-to-key", key = "#tenantId", unless = "#result == null")
    private String convertTenantIdToTenantKey(Long tenantId) {
        try {
            // Look up tenant in database using tenantId
            Tenant tenant = tenantRepository.findById(tenantId)
                .orElseThrow(() -> new RuntimeException("Tenant not found with ID: " + tenantId));
            
            log.info("Found tenant: {} with key: {}", tenantId, tenant.getTenantKey());
            return tenant.getTenantKey();
        } catch (Exception e) {
            log.error("Error converting tenantId to tenantKey: {}", tenantId, e);
            throw new RuntimeException("Invalid tenant ID: " + tenantId, e);
        }
    }

    /**
     * Convert tenantKey to tenantId using database lookup with caching
     */
    @Cacheable(value = "tenant-key-to-id", key = "#tenantKey", unless = "#result == null")
    private Long convertTenantKeyToTenantId(String tenantKey) {
        try {
            // Look up tenant in database using tenantKey
            Tenant tenant = tenantRepository.findByTenantKey(tenantKey)
                .orElseThrow(() -> new RuntimeException("Tenant not found with key: " + tenantKey));
            
            log.info("Found tenant: {} with ID: {}", tenantKey, tenant.getId());
            return tenant.getId();
        } catch (Exception e) {
            log.error("Error converting tenantKey to tenantId: {}", tenantKey, e);
            throw new RuntimeException("Invalid tenant key: " + tenantKey, e);
        }
    }

    /**
     * Create a new Penny Bot
     */
    @Transactional("messageTransactionManager")
    public PennyBotResponse createBot(String ownerId, PennyBotRequest request) {
        // Check create permissions
        if (!canManageBots(ownerId, request.tenantKey())) {
            throw new RuntimeException("Insufficient privileges to create bots. Only OWNER/ADMIN can create bots.");
        }
        
        log.info("Creating Penny bot: {}", request.botName());

        // Get tenant ID for validation
        log.info("🔄 [CONVERT] Converting tenantKey to tenantId: {}", request.tenantKey());
        Long tenantId = convertTenantKeyToTenantId(request.tenantKey());
        log.info("✅ [CONVERT] Converted tenantKey {} to tenantId: {}", request.tenantKey(), tenantId);
        
        // ✅ VALIDATE CHATBOT LIMIT FROM SIMPLE PAYMENT SYSTEM
        log.info("🔍 [VALIDATION] Starting chatbot limit validation for tenant {} before creating Penny bot", tenantId);
        try {
            limitValidationService.validateChatbotCreation(tenantId);
            log.info("✅ [VALIDATION SUCCESS] Chatbot limit validation passed for tenant {} (PennyBot creation)", tenantId);
        } catch (Exception e) {
            log.error("❌ [VALIDATION FAILED] Chatbot limit validation failed for tenant {}: {}", tenantId, e.getMessage());
            throw e;  // Re-throw the exception
        }

        // Check if bot name already exists for tenant (simplified check)
        log.info("🔍 [NAME CHECK] Checking if bot name '{}' already exists for tenant: {}", request.botName(), tenantId);
        List<PennyBot> existingBots = pennyBotRepository.findByTenantIdAndIsActiveTrue(tenantId);
        boolean nameExists = existingBots.stream()
                .anyMatch(bot -> bot.getBotName().equals(request.botName()));
        
        if (nameExists) {
            log.error("❌ [NAME EXISTS] Bot name '{}' already exists for tenant: {}", request.botName(), tenantId);
            throw new IllegalStateException("Bot with name '" + request.botName() + "' already exists for tenant");
        }
        log.info("✅ [NAME OK] Bot name '{}' is available for tenant: {}", request.botName(), tenantId);

        log.info("🏗️ [CREATE] Starting Penny bot creation process for bot: {}", request.botName());

        PennyBot pennyBot = PennyBot.builder()
                .id(UUID.randomUUID())
                .botName(request.botName())
                .botType(request.botType())
                .tenantId(tenantId)
                .ownerId(request.ownerId())
                .pennyBotId(request.pennyBotId())
                .description(request.description())
                .isActive(true)
                .isEnabled(true)
                .build();

        log.info("💾 [SAVE] Saving Penny bot to database: {} (ID: {})", pennyBot.getBotName(), pennyBot.getId());
        PennyBot saved = pennyBotRepository.save(pennyBot);
        log.info("✅ [SAVED] Penny bot saved successfully: {} with ID: {}", saved.getBotName(), saved.getId());

        log.info("🔄 [RESPONSE] Building response for Penny bot: {}", saved.getBotName());

        PennyBotResponse response = PennyBotResponse.builder()
                .id(saved.getId())
                .botName(saved.getBotName())
                .botType(saved.getBotType())
                .tenantKey(convertTenantIdToTenantKey(saved.getTenantId()))
                .ownerId(saved.getOwnerId())
                .pennyBotId(saved.getPennyBotId())
                .description(saved.getDescription())
                .isActive(saved. isActive())
                .isEnabled(saved.isEnabled())
                .createdAt(saved.getCreatedAt())
                .updatedAt(saved.getUpdatedAt())
                .build();
        
        log.info("✅ [COMPLETE] Penny bot creation completed successfully: {} (ID: {})", saved.getBotName(), saved.getId());
        return response;
    }

    /**
     * Get Penny Bot by ID
     */
    @Cacheable(value = "chatbots", key = "#id", unless = "#result == null")
    public PennyBotResponse getBotById(UUID id) {
        Long tenantId = TenantContext.getTenantId();
        if (tenantId == null) {
            throw new IllegalStateException("Tenant context not found");
        }
        PennyBot bot = pennyBotRepository.findByIdAndTenantId(id, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Penny bot not found: " + id));

        return PennyBotResponse.builder()
                .id(bot.getId())
                .botName(bot.getBotName())
                .botType(bot.getBotType())
                .tenantKey(convertTenantIdToTenantKey(bot.getTenantId()))
                .ownerId(bot.getOwnerId())
                .pennyBotId(bot.getPennyBotId())
                .description(bot.getDescription())
                .isActive(bot. isActive())
                .isEnabled(bot.isEnabled())
                .createdAt(bot.getCreatedAt())
                .updatedAt(bot.getUpdatedAt())
                .build();
    }

    /**
     * Get all Penny Bots for a tenant
     */
    public List<PennyBotResponse> getBotsByTenant(Long tenantId) {
        List<PennyBot> bots = pennyBotRepository.findByTenantIdAndIsActiveTrue(tenantId);
        
        return bots.stream()
                .map(bot -> PennyBotResponse.builder()
                        .id(bot.getId())
                        .botName(bot.getBotName())
                        .botType(bot.getBotType())
                        .tenantKey(convertTenantIdToTenantKey(bot.getTenantId()))
                        .ownerId(bot.getOwnerId())
                        .pennyBotId(bot.getPennyBotId())
                        .description(bot.getDescription())
                        .isActive(bot. isActive())
                        .isEnabled(bot.isEnabled())
                        .createdAt(bot.getCreatedAt())
                        .updatedAt(bot.getUpdatedAt())
                        .build())
                .collect(Collectors.toList());
    }

    /**
     * Get all active Penny Bots for a tenant
     */
    public List<PennyBotResponse> getActiveBotsByTenant(Long tenantId) {
        List<PennyBot> bots = pennyBotRepository.findByTenantIdAndIsActiveTrue(tenantId);
        
        return bots.stream()
                .filter(PennyBot::isEnabled)
                .map(bot -> PennyBotResponse.builder()
                        .id(bot.getId())
                        .botName(bot.getBotName())
                        .botType(bot.getBotType())
                        .tenantKey(convertTenantIdToTenantKey(bot.getTenantId()))
                        .ownerId(bot.getOwnerId())
                        .pennyBotId(bot.getPennyBotId())
                        .description(bot.getDescription())
                        .isActive(bot. isActive())
                        .isEnabled(bot.isEnabled())
                        .createdAt(bot.getCreatedAt())
                        .updatedAt(bot.getUpdatedAt())
                        .build())
                .collect(Collectors.toList());
    }

    /**
     * Update Penny Bot
     */
    @CacheEvict(value = "chatbots", key = "#id")
    @Transactional("messageTransactionManager")
    public PennyBotResponse updateBot(UUID id, PennyBotRequest request) {
        log.info("Updating Penny bot: {}", id);

        Long tenantId = TenantContext.getTenantId();
        if (tenantId == null) {
            throw new IllegalStateException("Tenant context not found");
        }
        PennyBot existingBot = pennyBotRepository.findByIdAndTenantId(id, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Penny bot not found: " + id));

        existingBot.setBotName(request.botName());
        existingBot.setBotType(request.botType());
        existingBot.setOwnerId(request.ownerId());
        existingBot.setPennyBotId(request.pennyBotId());
        existingBot.setDescription(request.description());

        PennyBot updated = pennyBotRepository.save(existingBot);
        log.info("Updated Penny bot: {}", updated.getBotName());

        return PennyBotResponse.builder()
                .id(updated.getId())
                .botName(updated.getBotName())
                .botType(updated.getBotType())
                .tenantKey(convertTenantIdToTenantKey(updated.getTenantId()))
                .ownerId(updated.getOwnerId())
                .pennyBotId(updated.getPennyBotId())
                .description(updated.getDescription())
                .isActive(updated. isActive())
                .isEnabled(updated.isEnabled())
                .createdAt(updated.getCreatedAt())
                .updatedAt(updated.getUpdatedAt())
                .build();
    }

    /**
     * Enable Penny Bot
     */
    @CacheEvict(value = "chatbots", key = "#id")
    @Transactional("messageTransactionManager")
    public void enableBot(UUID id) {
        log.info("Enabling Penny bot: {}", id);
        Long tenantId = TenantContext.getTenantId();
        if (tenantId == null) {
            throw new IllegalStateException("Tenant context not found");
        }
        PennyBot bot = pennyBotRepository.findByIdAndTenantId(id, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Penny bot not found: " + id));

        // Update fields directly since setters don't exist
        bot.setActive(true);
        bot.setEnabled(true);
        pennyBotRepository.save(bot);
    }

    /**
     * Disable Penny Bot
     */
    @CacheEvict(value = "chatbots", key = "#id")
    @Transactional("messageTransactionManager")
    public void disableBot(UUID id) {
        log.info("Disabling Penny bot: {}", id);
        Long tenantId = TenantContext.getTenantId();
        if (tenantId == null) {
            throw new IllegalStateException("Tenant context not found");
        }
        PennyBot bot = pennyBotRepository.findByIdAndTenantId(id, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Penny bot not found: " + id));

        // Update fields directly since setters don't exist
        bot.setActive(false);
        bot.setEnabled(false);
        pennyBotRepository.save(bot);
    }

    /**
     * Delete Penny Bot
     */
    @CacheEvict(value = "chatbots", key = "#id")
    @Transactional("messageTransactionManager")
    public void deleteBot(UUID id) {
        log.info("Deleting Penny bot: {}", id);
        Long tenantId = TenantContext.getTenantId();
        if (tenantId == null) {
            throw new IllegalStateException("Tenant context not found");
        }
        PennyBot bot = pennyBotRepository.findByIdAndTenantId(id, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Penny bot not found: " + id));

        pennyBotRepository.delete(bot);
    }

    /**
     * Get Penny Bots with pagination
     */
    public Page<PennyBotResponse> getBotsByTenant(Long tenantId, Pageable pageable) {
        // ✅ Filter chính xác theo tenantId, tránh data leak giữa các tenant
        Page<PennyBot> bots = pennyBotRepository.findByTenantIdAndIsActiveTruePaged(tenantId, pageable);
        
        return bots.map(bot -> PennyBotResponse.builder()
                .id(bot.getId())
                .botName(bot.getBotName())
                .botType(bot.getBotType())
                .tenantKey(convertTenantIdToTenantKey(bot.getTenantId()))
                .ownerId(bot.getOwnerId())
                .pennyBotId(bot.getPennyBotId())
                .description(bot.getDescription())
                .isActive(bot. isActive())
                .isEnabled(bot.isEnabled())
                .createdAt(bot.getCreatedAt())
                .updatedAt(bot.getUpdatedAt())
                .build());
    }

    /**
     * Search Penny Bots
     */
    public Page<PennyBotResponse> searchBots(Long tenantId, String keyword, Pageable pageable) {
        // ✅ Filter chính xác theo tenantId + keyword, tránh data leak giữa các tenant
        Page<PennyBot> bots = (keyword != null && !keyword.isBlank())
                ? pennyBotRepository.searchByTenantIdAndBotName(tenantId, keyword, pageable)
                : pennyBotRepository.findByTenantIdAndIsActiveTruePaged(tenantId, pageable);
        
        return bots.map(bot -> PennyBotResponse.builder()
                .id(bot.getId())
                .botName(bot.getBotName())
                .botType(bot.getBotType())
                .tenantKey(convertTenantIdToTenantKey(bot.getTenantId()))
                .ownerId(bot.getOwnerId())
                .pennyBotId(bot.getPennyBotId())
                .description(bot.getDescription())
                .isActive(bot. isActive())
                .isEnabled(bot.isEnabled())
                .createdAt(bot.getCreatedAt())
                .updatedAt(bot.getUpdatedAt())
                .build());
    }

    /**
     * Check if bot name exists for tenant
     */
    public boolean botNameExists(Long tenantId, String botName) {
        List<PennyBot> existingBots = pennyBotRepository.findByTenantIdAndIsActiveTrue(tenantId);
        return existingBots.stream()
                .anyMatch(bot -> bot.getBotName().equals(botName));
    }

    /**
     * Get bot count by tenant
     */
    public long getBotCountByTenant(Long tenantId) {
        return pennyBotRepository.findByTenantIdAndIsActiveTrue(tenantId).size();
    }
    
    private boolean canManageBots(String userId, String tenantKey) {
        try {
            Long contextTenantId = TenantContext.getTenantId();
            Long auditTenantId = contextTenantId;
            if (tenantKey != null && !tenantKey.isBlank()) {
                auditTenantId = tenantRepository.findByTenantKey(tenantKey)
                        .map(Tenant::getId)
                        .orElse(contextTenantId);
            }

            // System ADMIN break-glass đi qua TenantAccessGuard để ghi audit log
            if (tenantAccessGuard.allowAdminBreakGlass(auditTenantId, userId, "PENNY_BOT_CREATE")) {
                return true;
            }

            User user = userRepository.findByEmail(userId).orElse(null);
            if (user == null) return false;
            
            if (contextTenantId == null) return false;
            
            TenantMember member = tenantMemberRepository
                    .findByTenant_IdAndUserId(contextTenantId, user.getId())
                    .orElse(null);
            
            if (member == null || member.getStatus() != MembershipStatus.ACTIVE) {
                return false;
            }
            
            // OWNER hoặc EDITOR đều có thể quản lý bots (consistent với Controller permission)
            return member.getRole() == TenantRole.OWNER || member.getRole() == TenantRole.EDITOR;
            
        } catch (Exception e) {
            log.error("Error checking bot management permissions for user: {}", userId, e);
            return false;
        }
    }
}
