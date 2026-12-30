package com.chatbot.core.penny.controller;

import com.chatbot.core.kernel.tenant.TenantContext;
import com.chatbot.core.kernel.tenant.TenantPermissionValidator;
import com.chatbot.core.kernel.tenant.exception.InsufficientPermissionException;
import com.chatbot.core.penny.security.PennyRateLimiter;
import com.chatbot.core.penny.service.PennyBotApiKeyService;
import com.chatbot.core.penny.service.PennyBotManager;
import com.chatbot.core.penny.model.PennyBot;
import com.chatbot.core.penny.model.PennyBotType;
import com.chatbot.core.penny.dto.AutoCreatePennyBotRequest;
import com.chatbot.core.penny.dto.CreatePennyBotApiKeyRequest;
import com.chatbot.core.penny.dto.CreatePennyBotRequest;
import com.chatbot.core.penny.dto.ImportPennyBotConfigRequest;
import com.chatbot.core.penny.dto.PennyBotChatRequest;
import com.chatbot.core.penny.dto.UpdatePennyBotRequest;
import com.chatbot.core.penny.rules.BotRuleManager;
import com.chatbot.core.penny.rules.ResponseTemplateManager;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import jakarta.servlet.http.HttpServletRequest;
import java.security.Principal;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import com.chatbot.shared.utils.DateUtils;
import com.chatbot.shared.dto.ApiResponse;

/**
 * Penny Bot Controller - Unified bot management API
 * All exceptions bubble up to GlobalExceptionHandler for standardized ErrorResponse output.
 */
@RestController
@RequestMapping("/api/penny/bots")
@Slf4j
public class PennyBotController {

    private final PennyBotManager pennyBotManager;
    private final TenantPermissionValidator tenantPermissionValidator;
    private final BotRuleManager botRuleManager;
    private final ResponseTemplateManager responseTemplateManager;
    private final PennyBotApiKeyService pennyBotApiKeyService;
    private final PennyRateLimiter pennyRateLimiter;

    public PennyBotController(PennyBotManager pennyBotManager, 
                              TenantPermissionValidator tenantPermissionValidator,
                              BotRuleManager botRuleManager,
                              ResponseTemplateManager responseTemplateManager,
                              PennyBotApiKeyService pennyBotApiKeyService,
                              PennyRateLimiter pennyRateLimiter) {
        this.pennyBotManager = pennyBotManager;
        this.tenantPermissionValidator = tenantPermissionValidator;
        this.botRuleManager = botRuleManager;
        this.responseTemplateManager = responseTemplateManager;
        this.pennyBotApiKeyService = pennyBotApiKeyService;
        this.pennyRateLimiter = pennyRateLimiter;
    }
    
    private Long getValidatedTenantId() {
        Long tenantId = TenantContext.getTenantId();
        if (tenantId == null) {
            throw new IllegalStateException("Tenant context not found. Please provide X-Tenant-Key header");
        }
        return tenantId;
    }

    private void validateOwnerOrEditor(Long tenantId, String userEmail, String action) {
        if (!tenantPermissionValidator.isOwnerOrEditor(tenantId, userEmail)) {
            throw new InsufficientPermissionException("Only OWNER or EDITOR can " + action);
        }
    }

    /**
     * Create new Penny-enhanced bot (OWNER or EDITOR only)
     */
    @PostMapping
    public ResponseEntity<ApiResponse<Map<String, Object>>> createBot(
            @RequestBody CreatePennyBotRequest request,
            Principal principal) {

        Long tenantId = getValidatedTenantId();
        String ownerId = principal.getName();
        validateOwnerOrEditor(tenantId, ownerId, "create bots");

        String botName = request.getBotName();
        String botTypeStr = request.getBotType();
        String description = request.getBotDescription();

        PennyBotType botType = PennyBotType.fromString(botTypeStr);

        log.info("🤖 Creating Penny bot for owner: {} in tenant: {}", ownerId, tenantId);

        PennyBot createdBot = pennyBotManager.createBot(ownerId, botName, botType, description);

        return ResponseEntity.ok(ApiResponse.success(Map.of(
            "botId", createdBot.getId().toString(),
            "botName", createdBot.getBotName(),
            "botType", createdBot.getBotType().name(),
            "pennyBotId", createdBot.getPennyBotId(),
            "tenantId", tenantId,
            "ownerId", ownerId,
            "status", "created",
            "message", "Penny bot created successfully"
        )));
    }
    
    /**
     * Auto-create bot for Facebook connection (OWNER or EDITOR only)
     */
    @PostMapping("/auto")
    public ResponseEntity<ApiResponse<Map<String, Object>>> autoCreateBot(
            @RequestBody AutoCreatePennyBotRequest request,
            Principal principal) {

        Long tenantId = getValidatedTenantId();
        String ownerId = principal.getName();
        validateOwnerOrEditor(tenantId, ownerId, "auto-create bots");

        String pageId = request.pageId();

        log.info("🤖 Auto-creating Penny bot for page: {} by owner: {}", pageId, ownerId);

        PennyBot createdBot = pennyBotManager.autoCreateBotForConnection(ownerId, pageId);

        return ResponseEntity.ok(ApiResponse.success(Map.of(
            "botId", createdBot.getId().toString(),
            "pageId", pageId,
            "ownerId", ownerId,
            "botType", createdBot.getBotType().name(),
            "status", "auto-created",
            "message", "Penny bot auto-created for Facebook connection"
        )));
    }
    
    /**
     * Get all bots for current owner
     */
    @GetMapping
    public ResponseEntity<ApiResponse<List<Map<String, Object>>>> getBots(Principal principal) {
        Long tenantId = getValidatedTenantId();
        String ownerId = principal.getName();
        
        log.info("📋 Getting Penny bots for owner: {} in tenant: {}", ownerId, tenantId);
        
        List<PennyBot> bots = pennyBotManager.getBotsForOwner(ownerId);
        
        List<Map<String, Object>> response = bots.stream()
            .map(bot -> {
                Map<String, Object> botMap = new java.util.HashMap<>();
                botMap.put("botId", bot.getId().toString());
                botMap.put("botName", bot.getBotName());
                botMap.put("botType", bot.getBotType().name());
                botMap.put("pennyBotId", bot.getPennyBotId());
                botMap.put("isActive", bot. isActive());
                botMap.put("isEnabled", bot.isEnabled());
                botMap.put("createdAt", bot.getCreatedAt().toString());
                botMap.put("description", bot.getDescription() != null ? bot.getDescription() : "");
                return botMap;
            })
            .collect(Collectors.toList());
        
        return ResponseEntity.ok(ApiResponse.success(response));
    }

    /**
     * Get single bot by ID
     */
    @GetMapping("/{botId}")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getBotById(@PathVariable String botId) {
        Long tenantId = getValidatedTenantId();
        log.info("🔍 Getting bot details for ID: {} in tenant: {}", botId, tenantId);
        
        UUID botUuid = UUID.fromString(botId);
        PennyBot bot = pennyBotManager.getBot(botUuid);
        
        Map<String, Object> botMap = new java.util.HashMap<>();
        botMap.put("botId", bot.getId().toString());
        botMap.put("botName", bot.getBotName());
        botMap.put("botType", bot.getBotType().name());
        botMap.put("pennyBotId", bot.getPennyBotId());
        botMap.put("isActive", bot. isActive());
        botMap.put("isEnabled", bot.isEnabled());
        botMap.put("createdAt", bot.getCreatedAt().toString());
        botMap.put("description", bot.getDescription() != null ? bot.getDescription() : "");
        
        return ResponseEntity.ok(ApiResponse.success(botMap));
    }
    
    /**
     * Get bot health status
     */
    @GetMapping("/{botId}/health")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getBotHealth(@PathVariable String botId) {
        Long tenantId = getValidatedTenantId();
        log.info("🏥 Getting health status for bot: {} in tenant: {}", botId, tenantId);
        
        UUID botUuid = UUID.fromString(botId);
        Map<String, Object> health = pennyBotManager.getBotHealth(botUuid);
        
        return ResponseEntity.ok(ApiResponse.success(health));
    }
    
    /**
     * Update bot information (OWNER or EDITOR only)
     */
    @PutMapping("/{botId}")
    public ResponseEntity<ApiResponse<Map<String, Object>>> updateBot(
            @PathVariable String botId,
            @RequestBody UpdatePennyBotRequest updates,
            Principal principal) {

        Long tenantId = getValidatedTenantId();
        String ownerId = principal.getName();
        validateOwnerOrEditor(tenantId, ownerId, "update bots");

        UUID botUuid = UUID.fromString(botId);

        log.info("📝 Updating Penny bot: {} by owner: {}", botId, ownerId);

        PennyBot updatedBot = pennyBotManager.updateBot(botUuid, updates.toUpdateMap(), ownerId);

        return ResponseEntity.ok(ApiResponse.success(Map.of(
            "botId", updatedBot.getId().toString(),
            "botName", updatedBot.getBotName(),
            "botType", updatedBot.getBotType().name(),
            "isActive", updatedBot. isActive(),
            "isEnabled", updatedBot.isEnabled(),
            "description", updatedBot.getDescription() != null ? updatedBot.getDescription() : "",
            "message", "Penny bot updated successfully"
        )));
    }
    
    /**
     * Toggle bot status (active/inactive) (OWNER or EDITOR only)
     */
    @PutMapping("/{botId}/toggle")
    public ResponseEntity<ApiResponse<Map<String, Object>>> toggleBotStatus(
            @PathVariable String botId,
            @RequestParam boolean enabled,
            Principal principal) {

        Long tenantId = getValidatedTenantId();
        String ownerId = principal.getName();
        validateOwnerOrEditor(tenantId, ownerId, "toggle bot status");

        UUID botUuid = UUID.fromString(botId);

        log.info("🔄 Toggling Penny bot: {} to {} by owner: {}", botId, enabled ? "enabled" : "disabled", ownerId);

        PennyBot updatedBot = pennyBotManager.toggleBotStatus(botUuid, enabled, ownerId);

        return ResponseEntity.ok(ApiResponse.success(Map.of(
            "botId", updatedBot.getId().toString(),
            "botName", updatedBot.getBotName(),
            "isActive", updatedBot. isActive(),
            "isEnabled", updatedBot.isEnabled(),
            "botType", updatedBot.getBotType().name(),
            "message", "Penny bot status updated successfully"
        )));
    }
    
    /**
     * Get bot analytics
     */
    @GetMapping("/{botId}/analytics")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getBotAnalytics(
            @PathVariable String botId,
            @RequestParam(defaultValue = "7days") String timeRange,
            Principal principal) {
        
        Long tenantId = getValidatedTenantId();
        String ownerId = principal.getName();
        UUID botUuid = UUID.fromString(botId);
        
        log.info("📊 Getting analytics for bot: {} by owner: {} in tenant: {} with range: {}", botId, ownerId, tenantId, timeRange);
        
        Map<String, Object> analytics = pennyBotManager.getBotAnalytics(botUuid, timeRange, ownerId);
        return ResponseEntity.ok(ApiResponse.success(analytics));
    }
    
    /**
     * Chat with bot
     */
    @PostMapping("/{botId}/chat")
    public ResponseEntity<ApiResponse<Map<String, Object>>> chatWithBot(
            @PathVariable String botId,
            @RequestBody PennyBotChatRequest request,
            Principal principal) {
        
        Long tenantId = getValidatedTenantId();
        String ownerId = principal.getName();
        UUID botUuid = UUID.fromString(botId);
        String message = request.message();
        boolean isTestMode = "true".equals(request.testMode());
        
        log.info("💬 Chatting with Penny bot: {} by owner: {} in tenant: {} - Message: {} - TestMode: {}", botId, ownerId, tenantId, message, isTestMode);
        
        PennyBot bot = pennyBotManager.getBot(botUuid);
        if (!bot.getOwnerId().equals(ownerId)) {
            throw new AccessDeniedException("Not authorized to chat with this bot");
        }
        
        if (!bot. isActive() || !bot.isEnabled()) {
            throw new IllegalStateException("Bot is not active. Please activate the bot first.");
        }
        
        String botResponse = pennyBotManager.processMessage(botUuid, message, ownerId, isTestMode);
        
        return ResponseEntity.ok(ApiResponse.success(Map.of(
            "botId", botId,
            "botName", bot.getBotName(),
            "message", message,
            "response", botResponse,
            "testMode", isTestMode,
            "timestamp", com.chatbot.shared.utils.DateUtils.nowUtcLocalDateTime().toString(),
            "status", "success"
        )));
    }
    
    /**
     * Chat with bot (public - requires API key authentication)
     */
    @PostMapping("/{botId}/chat/public")
    public ResponseEntity<ApiResponse<Map<String, Object>>> chatWithBotPublic(
            @PathVariable String botId,
            @RequestBody PennyBotChatRequest request,
            @RequestHeader(value = "X-Public-API-Key", required = false) String apiKey,
            HttpServletRequest httpRequest) {
        
        // Rate limit public endpoint per client IP before any processing
        String clientIp = extractClientIp(httpRequest);
        if (!pennyRateLimiter.allowPublic(clientIp)) {
            log.warn("⚠️ Public chat rate limited for IP: {} bot: {}", clientIp, botId);
            throw new AccessDeniedException("Rate limit exceeded. Please try again later.");
        }
        
        UUID botUuid = UUID.fromString(botId);
        String message = request.message();
        
        log.info("💬 Public chat with Penny bot: {} - Message: {}", botId, message);
        
        // Per-bot API keys take precedence; the shared env key is only a
        // backward-compatible fallback for bots without configured keys.
        // Validate the key BEFORE resolving the bot or mutating TenantContext.
        Long authorizedKeyTenantId = null;
        boolean authorized;
        if (pennyBotApiKeyService.hasActiveKeys(botUuid)) {
            java.util.Optional<Long> keyTenantId = pennyBotApiKeyService.resolveValidPublicKeyTenantId(botUuid, apiKey);
            authorized = keyTenantId.isPresent();
            authorizedKeyTenantId = keyTenantId.orElse(null);
        } else {
            authorized = isValidPublicApiKey(apiKey);
        }
        if (!authorized) {
            log.warn("⚠️ Invalid or missing API key for public chat with bot: {}", botId);
            throw new AccessDeniedException("Invalid or missing API key");
        }

        Long previousTenantId = TenantContext.getTenantId();
        try {
            PennyBot bot = pennyBotManager.getBotForPublic(botUuid);
            if (authorizedKeyTenantId != null && !authorizedKeyTenantId.equals(bot.getTenantId())) {
                log.warn("⚠️ Public API key tenant mismatch for bot: {}", botId);
                throw new AccessDeniedException("Invalid or missing API key");
            }
            if (!bot. isActive() || !bot.isEnabled()) {
                throw new IllegalStateException("Bot is not active. Please activate the bot first.");
            }
            String botResponse = pennyBotManager.processMessage(botUuid, message, "public", false);
            return ResponseEntity.ok(ApiResponse.success(Map.of(
                "botId", botId,
                "botName", bot.getBotName(),
                "message", message,
                "response", botResponse,
                "timestamp", com.chatbot.shared.utils.DateUtils.nowUtcLocalDateTime().toString(),
                "status", "success"
            )));
        } finally {
            if (previousTenantId != null) {
                TenantContext.setTenantId(previousTenantId);
            } else {
                TenantContext.clear();
            }
        }
    }
    
    private String extractClientIp(HttpServletRequest request) {
        return request.getRemoteAddr();
    }

    private boolean isValidPublicApiKey(String apiKey) {
        String expectedKey = System.getenv("PENNY_PUBLIC_API_KEY");
        if (expectedKey == null || expectedKey.isBlank()) {
            log.warn("⚠️ PENNY_PUBLIC_API_KEY not configured, public endpoint disabled");
            return false;
        }
        if (apiKey == null) return false;
        return java.security.MessageDigest.isEqual(
                expectedKey.getBytes(java.nio.charset.StandardCharsets.UTF_8),
                apiKey.getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }

    /**
     * Create a public API key for a bot (OWNER only). Plaintext returned once.
     */
    @PostMapping("/{botId}/api-keys")
    public ResponseEntity<ApiResponse<Map<String, Object>>> createApiKey(
            @PathVariable String botId,
            @RequestBody(required = false) CreatePennyBotApiKeyRequest request,
            Principal principal) {
        Long tenantId = getValidatedTenantId();
        UUID botUuid = UUID.fromString(botId);
        String name = request != null ? request.name() : null;

        Map<String, Object> result = pennyBotApiKeyService.createApiKey(
            botUuid, tenantId, name, principal.getName());
        return ResponseEntity.ok(ApiResponse.success(result));
    }

    /**
     * List public API keys for a bot (OWNER only, metadata only).
     */
    @GetMapping("/{botId}/api-keys")
    public ResponseEntity<ApiResponse<Map<String, Object>>> listApiKeys(
            @PathVariable String botId,
            Principal principal) {
        Long tenantId = getValidatedTenantId();
        UUID botUuid = UUID.fromString(botId);

        List<com.chatbot.core.penny.model.PennyBotApiKey> keys =
            pennyBotApiKeyService.listApiKeys(botUuid, tenantId, principal.getName());

        List<Map<String, Object>> keyList = keys.stream().map(k -> Map.<String, Object>of(
            "id", k.getId().toString(),
            "keyPrefix", k.getKeyPrefix(),
            "name", k.getName() != null ? k.getName() : "",
            "isActive", k. isActive(),
            "expiresAt", k.getExpiresAt() != null ? k.getExpiresAt().toString() : "",
            "lastUsedAt", k.getLastUsedAt() != null ? k.getLastUsedAt().toString() : "",
            "createdAt", k.getCreatedAt().toString()
        )).collect(Collectors.toList());

        return ResponseEntity.ok(ApiResponse.success(Map.of("apiKeys", keyList)));
    }

    /**
     * Revoke a public API key (OWNER only).
     */
    @DeleteMapping("/{botId}/api-keys/{keyId}")
    public ResponseEntity<ApiResponse<Map<String, String>>> revokeApiKey(
            @PathVariable String botId,
            @PathVariable String keyId,
            Principal principal) {
        Long tenantId = getValidatedTenantId();
        UUID botUuid = UUID.fromString(botId);
        UUID keyUuid = UUID.fromString(keyId);

        pennyBotApiKeyService.revokeApiKey(keyUuid, botUuid, tenantId, principal.getName());
        return ResponseEntity.ok(ApiResponse.success(Map.of("message", "API key revoked", "keyId", keyId)));
    }
    
    /**
     * Delete bot (hard delete) (OWNER or EDITOR only)
     */
    @DeleteMapping("/{botId}")
    public ResponseEntity<ApiResponse<Map<String, String>>> deleteBot(
            @PathVariable String botId,
            Principal principal) {

        Long tenantId = getValidatedTenantId();
        String ownerId = principal.getName();
        validateOwnerOrEditor(tenantId, ownerId, "delete bots");

        UUID botUuid = UUID.fromString(botId);

        log.info("🗑️ Deleting Penny bot: {} by owner: {}", botId, ownerId);

        boolean success = pennyBotManager.deleteBot(botUuid, ownerId);

        if (success) {
            return ResponseEntity.ok(ApiResponse.success(Map.of(
                "message", "Penny bot deleted successfully",
                "botId", botId
            )));
        } else {
            throw new IllegalStateException("Failed to delete Penny bot - unknown reason");
        }
    }

    /**
     * Export full bot configuration (AI settings + rules + templates)
     * This is for PennyBotConfig page - exports complete bot configuration
     */
    @GetMapping("/{botId}/config/export")
    public ResponseEntity<ApiResponse<Map<String, Object>>> exportFullBotConfig(
            @PathVariable String botId,
            Principal principal) {

        Long tenantId = getValidatedTenantId();
        String ownerId = principal.getName();

        UUID botUuid = UUID.fromString(botId);
        PennyBot bot = pennyBotManager.getBot(botUuid);

        if (!bot.getOwnerId().equals(ownerId)) {
            throw new AccessDeniedException("Not authorized to export this bot configuration");
        }

        log.info("📦 Exporting full bot configuration for: {}", botId);

        // Export bot settings
        Map<String, Object> botConfig = new java.util.HashMap<>();
        botConfig.put("botId", bot.getId().toString());
        botConfig.put("botName", bot.getBotName());
        botConfig.put("botType", bot.getBotType().name());
        botConfig.put("businessName", bot.getBusinessName() != null ? bot.getBusinessName() : "");
        botConfig.put("businessDescription", bot.getBusinessDescription() != null ? bot.getBusinessDescription() : "");
        botConfig.put("systemPrompt", bot.getSystemPrompt() != null ? bot.getSystemPrompt() : "");
        botConfig.put("confidenceThreshold", bot.getConfidenceThreshold());
        botConfig.put("providerType", bot.getProviderType() != null ? bot.getProviderType().name() : "OPENAI");
        botConfig.put("modelName", bot.getModelName() != null ? bot.getModelName() : "gpt-4o-mini");
        botConfig.put("temperature", bot.getTemperature() != null ? bot.getTemperature() : 0.7f);
        botConfig.put("personaStyle", bot.getPersonaStyle() != null ? bot.getPersonaStyle().name() : "PROFESSIONAL");
        botConfig.put("customInstructions", bot.getCustomInstructions() != null ? bot.getCustomInstructions() : "");
        botConfig.put("greetingMessage", bot.getGreetingMessage() != null ? bot.getGreetingMessage() : "");
        botConfig.put("fallbackMessage", bot.getFallbackMessage() != null ? bot.getFallbackMessage() : "");
        botConfig.put("configuration", bot.getConfiguration() != null ? bot.getConfiguration() : "");

        // Export rules
        List<Map<String, Object>> rules = botRuleManager.getRulesForBot(botUuid).stream()
            .map(rule -> {
                Map<String, Object> ruleMap = new java.util.HashMap<>();
                ruleMap.put("id", rule.getId().toString());
                ruleMap.put("name", rule.getName());
                ruleMap.put("description", rule.getDescription() != null ? rule.getDescription() : "");
                ruleMap.put("ruleType", rule.getRuleType().name());
                ruleMap.put("triggerType", rule.getTriggerType().name());
                ruleMap.put("triggerValue", rule.getTriggerValue() != null ? rule.getTriggerValue() : "");
                ruleMap.put("condition", rule.getCondition() != null ? rule.getCondition() : "");
                ruleMap.put("action", rule.getAction() != null ? rule.getAction() : "");
                ruleMap.put("priority", rule.getPriority());
                ruleMap.put("isActive", rule.getIsActive());
                return ruleMap;
            })
            .collect(Collectors.toList());

        // Export templates
        List<Map<String, Object>> templates = responseTemplateManager.getTemplatesForBot(botUuid).stream()
            .map(template -> {
                Map<String, Object> templateMap = new java.util.HashMap<>();
                templateMap.put("id", template.getId().toString());
                templateMap.put("name", template.getName());
                templateMap.put("description", template.getDescription() != null ? template.getDescription() : "");
                templateMap.put("intent", template.getIntent() != null ? template.getIntent() : "");
                templateMap.put("templateText", template.getTemplateText() != null ? template.getTemplateText() : "");
                templateMap.put("templateType", template.getTemplateType().name());
                templateMap.put("language", template.getLanguage() != null ? template.getLanguage() : "vi");
                templateMap.put("priority", template.getPriority());
                templateMap.put("variables", template.getVariables() != null ? template.getVariables() : Map.of());
                templateMap.put("quickReplies", template.getQuickReplies() != null ? template.getQuickReplies() : List.of());
                templateMap.put("isActive", template.getIsActive());
                return templateMap;
            })
            .collect(Collectors.toList());

        Map<String, Object> exportData = Map.of(
            "version", "2.1",
            "exportedAt", com.chatbot.shared.utils.DateUtils.nowUtcLocalDateTime().toString(),
            "botConfig", botConfig,
            "rules", rules,
            "templates", templates,
            "rulesCount", rules.size(),
            "templatesCount", templates.size()
        );

        return ResponseEntity.ok(ApiResponse.success(exportData));
    }

    /**
     * Import full bot configuration (AI settings + rules + templates)
     * This is for PennyBotConfig page - imports complete bot configuration
     */
    @PostMapping("/{botId}/config/import")
    @Transactional(value = "messageTransactionManager", rollbackFor = Exception.class)
    public ResponseEntity<ApiResponse<Map<String, Object>>> importFullBotConfig(
            @PathVariable String botId,
            @RequestBody ImportPennyBotConfigRequest importData,
            Principal principal) {

        Long tenantId = getValidatedTenantId();
        String ownerId = principal.getName();
        validateOwnerOrEditor(tenantId, ownerId, "import bot configuration");

        UUID botUuid = UUID.fromString(botId);
        PennyBot bot = pennyBotManager.getBot(botUuid);

        if (!bot.getOwnerId().equals(ownerId)) {
            throw new AccessDeniedException("Not authorized to import this bot configuration");
        }

        log.info("📥 Importing full bot configuration for: {}", botId);

        int importedRules = 0;
        int importedTemplates = 0;
        int errors = 0;

        try {
            // Import bot settings
            Map<String, Object> botConfig = importData.botConfig();
            if (botConfig != null) {
                if (botConfig.containsKey("businessName")) {
                    bot.setBusinessName((String) botConfig.get("businessName"));
                }
                if (botConfig.containsKey("businessDescription")) {
                    bot.setBusinessDescription((String) botConfig.get("businessDescription"));
                }
                if (botConfig.containsKey("systemPrompt")) {
                    bot.setSystemPrompt((String) botConfig.get("systemPrompt"));
                }
                if (botConfig.containsKey("confidenceThreshold")) {
                    bot.setConfidenceThreshold(((Number) botConfig.get("confidenceThreshold")).floatValue());
                }
                if (botConfig.containsKey("providerType")) {
                    String providerType = (String) botConfig.get("providerType");
                    try {
                        bot.setProviderType(com.chatbot.core.penny.model.LlmProviderType.valueOf(providerType));
                    } catch (IllegalArgumentException e) {
                        log.warn("Invalid provider type: {}, keeping current", providerType);
                    }
                }
                if (botConfig.containsKey("fallbackProviderType")) {
                    Object fallback = botConfig.get("fallbackProviderType");
                    if (fallback == null || fallback.toString().isBlank()) {
                        bot.setFallbackProviderType(null);
                    } else {
                        try {
                            bot.setFallbackProviderType(com.chatbot.core.penny.model.LlmProviderType.valueOf(fallback.toString()));
                        } catch (IllegalArgumentException e) {
                            log.warn("Invalid fallback provider type: {}, keeping current", fallback);
                        }
                    }
                }
                if (botConfig.containsKey("modelName")) {
                    bot.setModelName((String) botConfig.get("modelName"));
                }
                if (botConfig.containsKey("temperature")) {
                    bot.setTemperature(((Number) botConfig.get("temperature")).floatValue());
                }
                if (botConfig.containsKey("personaStyle")) {
                    String personaStyle = (String) botConfig.get("personaStyle");
                    try {
                        bot.setPersonaStyle(com.chatbot.core.penny.model.BotPersonaStyle.valueOf(personaStyle));
                    } catch (IllegalArgumentException e) {
                        log.warn("Invalid persona style: {}, keeping current", personaStyle);
                    }
                }
                if (botConfig.containsKey("customInstructions")) {
                    bot.setCustomInstructions((String) botConfig.get("customInstructions"));
                }
                if (botConfig.containsKey("greetingMessage")) {
                    bot.setGreetingMessage((String) botConfig.get("greetingMessage"));
                }
                if (botConfig.containsKey("fallbackMessage")) {
                    bot.setFallbackMessage((String) botConfig.get("fallbackMessage"));
                }
                if (botConfig.containsKey("configuration")) {
                    bot.setConfiguration((String) botConfig.get("configuration"));
                }

                pennyBotManager.updateBot(botUuid, botConfig, ownerId);
                log.info("✅ Bot settings imported successfully");
            }

            // Import rules (using CustomLogicController's import logic)
            List<Map<String, Object>> rules = importData.rules();
            if (rules != null) {
                for (Map<String, Object> ruleData : rules) {
                    try {
                        // Create rule using BotRuleManager
                        String name = (String) ruleData.get("name");
                        String description = (String) ruleData.get("description");
                        String ruleType = (String) ruleData.get("ruleType");
                        String triggerType = (String) ruleData.get("triggerType");
                        String triggerValue = (String) ruleData.get("triggerValue");
                        String condition = (String) ruleData.get("condition");
                        String action = (String) ruleData.get("action");
                        Integer priority = ruleData.containsKey("priority") ? ((Number) ruleData.get("priority")).intValue() : 0;
                        Boolean isActive = ruleData.containsKey("isActive") ? (Boolean) ruleData.get("isActive") : true;

                        botRuleManager.createRule(
                            botUuid,
                            name,
                            description,
                            condition,
                            action,
                            com.chatbot.core.penny.rules.BotRule.RuleType.valueOf(ruleType),
                            com.chatbot.core.penny.rules.BotRule.TriggerType.valueOf(triggerType),
                            triggerValue,
                            priority,
                            ownerId
                        );
                        importedRules++;
                    } catch (Exception e) {
                        log.error("❌ Failed to import rule: {}", e.getMessage());
                        errors++;
                    }
                }
                log.info("✅ Imported {} rules", importedRules);
            }

            // Import templates
            List<Map<String, Object>> templates = importData.templates();
            if (templates != null) {
                for (Map<String, Object> templateData : templates) {
                    try {
                        String name = (String) templateData.get("name");
                        String description = (String) templateData.get("description");
                        String intent = (String) templateData.get("intent");
                        String templateText = (String) templateData.get("templateText");
                        String templateType = (String) templateData.get("templateType");
                        String language = (String) templateData.get("language");
                        Integer priority = templateData.containsKey("priority") ? ((Number) templateData.get("priority")).intValue() : 0;

                        @SuppressWarnings("unchecked")
                        Map<String, Object> variables = templateData.containsKey("variables")
                            ? (Map<String, Object>) templateData.get("variables")
                            : Map.of();

                        @SuppressWarnings("unchecked")
                        List<Map<String, Object>> quickReplies = templateData.containsKey("quickReplies")
                            ? (List<Map<String, Object>>) templateData.get("quickReplies")
                            : List.of();

                        responseTemplateManager.createTemplate(
                            botUuid,
                            name,
                            description,
                            intent,
                            templateText,
                            com.chatbot.core.penny.rules.ResponseTemplate.TemplateType.valueOf(templateType),
                            language,
                            priority,
                            variables,
                            quickReplies,
                            ownerId
                        );
                        importedTemplates++;
                    } catch (Exception e) {
                        log.error("❌ Failed to import template: {}", e.getMessage());
                        errors++;
                    }
                }
                log.info("✅ Imported {} templates", importedTemplates);
            }

            return ResponseEntity.ok(ApiResponse.success(Map.of(
                "message", "Bot configuration imported successfully",
                "importedRules", importedRules,
                "importedTemplates", importedTemplates,
                "errors", errors,
                "status", errors == 0 ? "success" : "partial_success"
            )));

        } catch (Exception e) {
            log.error("❌ Failed to import bot configuration: {}", e.getMessage(), e);
            throw new IllegalStateException("Failed to import bot configuration");
        }
    }
}
