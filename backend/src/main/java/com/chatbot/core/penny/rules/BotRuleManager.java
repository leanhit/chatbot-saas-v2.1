package com.chatbot.core.penny.rules;

import com.chatbot.core.penny.context.ConversationContext;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.expression.EvaluationContext;
import org.springframework.expression.ExpressionParser;
import org.springframework.expression.spel.standard.SpelExpressionParser;
import org.springframework.expression.spel.support.SimpleEvaluationContext;
import org.springframework.http.MediaType;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientResponseException;

import java.net.InetAddress;
import java.net.URI;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import com.chatbot.shared.utils.DateUtils;

/**
 * Bot Rule Manager - Quản lý rules tùy chỉnh cho bot
 */
@Service
@Slf4j
public class BotRuleManager {

    private final BotRuleRepository botRuleRepository;
    private final ResponseTemplateRepository responseTemplateRepository;
    private final BotWebhookDeadLetterRepository deadLetterRepository;
    private final ObjectMapper objectMapper;
    private final WebClient webClient;
    private final ExpressionParser spelParser = new SpelExpressionParser();

    private static final int DEFAULT_MAX_ATTEMPTS = 3;
    private static final long DEFAULT_RETRY_DELAY_MS = 500;
    private static final long MAX_RETRY_DELAY_MS = 10_000;
    private static final int MAX_SCRIPT_LENGTH = 500;
    private static final int MAX_SCRIPT_RESULT_LENGTH = 2_000;

    public BotRuleManager(BotRuleRepository botRuleRepository,
                         ResponseTemplateRepository responseTemplateRepository,
                         BotWebhookDeadLetterRepository deadLetterRepository,
                         ObjectMapper objectMapper,
                         WebClient webClient) {
        this.botRuleRepository = botRuleRepository;
        this.responseTemplateRepository = responseTemplateRepository;
        this.deadLetterRepository = deadLetterRepository;
        this.objectMapper = objectMapper;
        this.webClient = webClient;
    }

    /**
     * Create new rule
     */
    @Transactional("messageTransactionManager")
    @CacheEvict(value = "botRules", key = "#botId")
    public BotRule createRule(UUID botId, String name, String description, String condition,
                             String action, BotRule.RuleType ruleType, BotRule.TriggerType triggerType,
                             String triggerValue, Integer priority, String createdBy) {
        
        log.info("📝 Creating new rule: {} for bot: {}", name, botId);
        
        // Check if rule name already exists
        if (botRuleRepository.existsByBotIdAndNameAndIsActiveTrue(botId, name)) {
            throw new IllegalArgumentException("Rule with name '" + name + "' already exists for this bot");
        }
        
        BotRule rule = BotRule.builder()
                .id(UUID.randomUUID())
                .botId(botId)
                .name(name)
                .description(description)
                .condition(condition)
                .action(action)
                .ruleType(ruleType)
                .triggerType(triggerType)
                .triggerValue(triggerValue)
                .priority(priority != null ? priority : 0)
                .isActive(true)
                .createdBy(createdBy)
                .build();
        
        BotRule savedRule = botRuleRepository.save(rule);
        log.info("✅ Rule created successfully: {} (ID: {})", savedRule.getName(), savedRule.getId());
        
        return savedRule;
    }

    /**
     * Update existing rule scoped to a specific bot
     */
    @Transactional("messageTransactionManager")
    @CacheEvict(value = "botRules", key = "#botId")
    public BotRule updateRuleForBot(UUID botId, UUID ruleId, String name, String description, String condition,
                                    String action, Integer priority, Boolean isActive, String updatedBy) {
        BotRule rule = botRuleRepository.findByIdAndBotId(ruleId, botId)
                .orElseThrow(() -> new IllegalArgumentException("Rule not found for bot: " + ruleId));
        return applyRuleUpdate(rule, name, description, condition, action, priority, isActive, updatedBy);
    }

    /**
     * Update existing rule
     */
    @Transactional("messageTransactionManager")
    @CacheEvict(value = "botRules", key = "#result.botId")
    public BotRule updateRule(UUID ruleId, String name, String description, String condition,
                             String action, Integer priority, Boolean isActive, String updatedBy) {
        log.info("🔄 Updating rule: {}", ruleId);
        BotRule rule = botRuleRepository.findById(ruleId)
                .orElseThrow(() -> new IllegalArgumentException("Rule not found: " + ruleId));
        return applyRuleUpdate(rule, name, description, condition, action, priority, isActive, updatedBy);
    }

    private BotRule applyRuleUpdate(BotRule rule, String name, String description, String condition,
                                    String action, Integer priority, Boolean isActive, String updatedBy) {
        // Update fields
        if (name != null && !name.trim().isEmpty()) {
            rule.setName(name);
        }
        if (description != null) {
            rule.setDescription(description);
        }
        if (condition != null) {
            rule.setCondition(condition);
        }
        if (action != null) {
            rule.setAction(action);
        }
        if (priority != null) {
            rule.setPriority(priority);
        }
        if (isActive != null) {
            rule.setIsActive(isActive);
        }

        rule.setUpdatedBy(updatedBy);

        BotRule updatedRule = botRuleRepository.save(rule);
        log.info("✅ Rule updated successfully: {}", updatedRule.getId());

        return updatedRule;
    }

    /**
     * Delete rule scoped to a specific bot (soft delete)
     */
    @Transactional("messageTransactionManager")
    @CacheEvict(value = "botRules", key = "#botId")
    public boolean deleteRuleForBot(UUID botId, UUID ruleId, String deletedBy) {
        log.info("🗑️ Soft deleting rule: {} for bot: {} by: {}", ruleId, botId, deletedBy);
        try {
            BotRule rule = botRuleRepository.findByIdAndBotId(ruleId, botId)
                .orElseThrow(() -> new IllegalArgumentException("Rule not found for bot: " + ruleId));
            return softDelete(rule, deletedBy);
        } catch (Exception e) {
            log.error("❌ Error soft deleting rule {} for bot {}: {}", ruleId, botId, e.getMessage(), e);
            return false;
        }
    }

    /**
     * Delete rule (soft delete)
     */
    @Transactional("messageTransactionManager")
    @CacheEvict(value = "botRules", allEntries = true)
    public boolean deleteRule(UUID ruleId, String deletedBy) {
        log.info("🗑️ Soft deleting rule: {} by: {}", ruleId, deletedBy);

        try {
            BotRule rule = botRuleRepository.findById(ruleId)
                .orElseThrow(() -> new IllegalArgumentException("Rule not found: " + ruleId));
            return softDelete(rule, deletedBy);
        } catch (Exception e) {
            log.error("❌ Error soft deleting rule {}: {}", ruleId, e.getMessage(), e);
            return false;
        }
    }

    private boolean softDelete(BotRule rule, String deletedBy) {
        rule.setIsActive(false);
        rule.setDeletedAt(com.chatbot.shared.utils.DateUtils.nowUtcLocalDateTime());
        rule.setDeletedBy(deletedBy);
        botRuleRepository.save(rule);
        log.info("✅ Rule soft deleted successfully: {}", rule.getId());
        return true;
    }

    /**
     * Get rules for bot (for UI display - includes inactive rules)
     */
    public List<BotRule> getAllRulesForBot(UUID botId) {
        return botRuleRepository.findByBotIdOrderByPriorityDesc(botId);
    }

    /**
     * Get active rules for bot (for rule evaluation)
     */
    @Cacheable(value = "botRules", key = "#botId", unless = "#result.isEmpty()")
    public List<BotRule> getRulesForBot(UUID botId) {
        return botRuleRepository.findByBotIdAndIsActiveTrueOrderByPriorityDesc(botId);
    }

    /**
     * Get rules by type
     */
    public List<BotRule> getRulesByType(UUID botId, BotRule.TriggerType triggerType) {
        return botRuleRepository.findByBotIdAndTriggerTypeAndIsActiveTrueOrderByPriorityDesc(botId, triggerType);
    }

    /**
     * Evaluate rules for current context
     */
    public RuleEvaluationResult evaluateRules(UUID botId, String intent, String message, 
                                              ConversationContext context) {
        log.debug("🔍 Evaluating rules for bot: {}, intent: {}", botId, intent);
        
        List<BotRule> rules = getRulesForBot(botId);
        
        // Find matching rule
        for (BotRule rule : rules) {
            if (rule.matchesTrigger(intent, message, context.getMetadata())) {
                log.info("🎯 Rule matched: {} (ID: {})", rule.getName(), rule.getId());
                
                // Increment execution count
                rule.incrementExecutionCount();
                botRuleRepository.save(rule);
                
                // Process rule action
                String response = processRuleAction(rule, context);
                
                return RuleEvaluationResult.builder()
                        .matched(true)
                        .rule(rule)
                        .response(response)
                        .ruleType(rule.getRuleType())
                        .build();
            }
        }
        
        log.debug("❌ No rules matched for intent: {}", intent);
        return RuleEvaluationResult.builder()
                .matched(false)
                .build();
    }

    /**
     * Process rule action based on rule type
     */
    private String processRuleAction(BotRule rule, ConversationContext context) {
        try {
            switch (rule.getRuleType()) {
                case RESPONSE:
                    return processResponseAction(rule, context);
                case REDIRECT:
                    return processRedirectAction(rule, context);
                case WEBHOOK:
                    return processWebhookAction(rule, context);
                case SCRIPT:
                    return processScriptAction(rule, context);
                default:
                    return "Xin lỗi, tôi không hiểu yêu cầu của bạn.";
            }
        } catch (Exception e) {
            log.error("❌ Error processing rule action for rule {}: {}", rule.getId(), e.getMessage(), e);
            return "Xin lỗi, có lỗi xảy ra khi xử lý yêu cầu của bạn.";
        }
    }

    /**
     * Process response action
     */
    private String processResponseAction(BotRule rule, ConversationContext context) throws JsonProcessingException {
        try {
            Map<String, Object> actionData = objectMapper.readValue(rule.getAction(), Map.class);
            String responseText = (String) actionData.get("text");
            
            if (responseText == null) {
                responseText = "Xin lỗi, tôi không hiểu yêu cầu của bạn.";
            }
            
            // Replace variables in response
            return replaceVariables(responseText, context);
        } catch (JsonProcessingException e) {
            log.error("❌ Invalid JSON in rule action for rule {}: {}", rule.getId(), rule.getAction());
            log.error("❌ Parse error: {}", e.getMessage());
            // Fallback: treat action as plain text if JSON parsing fails
            return replaceVariables(rule.getAction(), context);
        }
    }

    /**
     * Process redirect action
     */
    private String processRedirectAction(BotRule rule, ConversationContext context) throws JsonProcessingException {
        Map<String, Object> actionData = objectMapper.readValue(rule.getAction(), Map.class);
        String redirectIntent = (String) actionData.get("intent");
        
        if (redirectIntent != null) {
            context.setLastIntent(redirectIntent);
            context.addIntentToHistory(redirectIntent);
        }
        
        return (String) actionData.getOrDefault("message", "Đang chuyển hướng...");
    }

    /**
     * Process webhook action - gọi HTTP POST đến URL trong action config
     */
    private String processWebhookAction(BotRule rule, ConversationContext context) throws JsonProcessingException {
        Map<String, Object> actionData = objectMapper.readValue(rule.getAction(), Map.class);
        String webhookUrl = (String) actionData.get("url");

        if (webhookUrl == null || webhookUrl.isBlank()) {
            log.warn("⚠️ Webhook rule {} has no 'url' in action config", rule.getId());
            return "Yêu cầu đã được ghi nhận nhưng cấu hình webhook bị thiếu URL.";
        }

        try {
            validateWebhookUrl(webhookUrl);
        } catch (IllegalArgumentException e) {
            log.warn("⚠️ Blocked unsafe webhook URL for rule {}: {}", rule.getId(), e.getMessage());
            return (String) actionData.getOrDefault("errorResponse",
                "Rất tiếc, cấu hình webhook không hợp lệ.");
        }

        try {
            // Build payload from context
            Map<String, Object> payload = new java.util.HashMap<>();
            payload.put("userId", context.getUserId());
            payload.put("botId", context.getBotId());
            payload.put("platform", context.getPlatform());
            payload.put("sessionId", context.getSessionId());
            payload.put("ruleId", rule.getId().toString());
            payload.put("ruleName", rule.getName());
            if (context.getMetadata() != null) {
                payload.put("metadata", context.getMetadata());
            }
            // Optional extra data from action config
            Object extraData = actionData.get("data");
            if (extraData != null) {
                payload.put("extra", extraData);
            }

            log.info("🌐 Calling webhook: {} for rule: {}", webhookUrl, rule.getId());

            // Extract optional bearer token
            String bearerToken = (String) actionData.get("bearerToken");

            int maxAttempts = getIntConfig(actionData, "maxAttempts", DEFAULT_MAX_ATTEMPTS);
            long baseDelayMs = getLongConfig(actionData, "retryDelayMs", DEFAULT_RETRY_DELAY_MS);

            Map<String, Object> webhookResponse = null;
            Exception lastError = null;
            int attemptsMade = 0;

            for (int attempt = 1; attempt <= maxAttempts; attempt++) {
                attemptsMade = attempt;
                try {
                    webhookResponse = callWebhook(webhookUrl, bearerToken, payload);
                    lastError = null;
                    break;
                } catch (Exception e) {
                    lastError = e;
                    boolean retryable = isRetryableWebhookError(e);
                    log.warn("⚠️ Webhook attempt {}/{} failed for rule {} (retryable={}): {}",
                            attempt, maxAttempts, rule.getId(), retryable, e.getMessage());
                    if (!retryable || attempt == maxAttempts) {
                        break;
                    }
                    long delayMs = Math.min(baseDelayMs * (1L << (attempt - 1)), MAX_RETRY_DELAY_MS);
                    try {
                        Thread.sleep(delayMs);
                    } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                        break;
                    }
                }
            }

            if (lastError == null) {
                // Extract response text from webhook response
                if (webhookResponse != null) {
                    Object responseText = webhookResponse.get("message");
                    if (responseText == null) responseText = webhookResponse.get("text");
                    if (responseText == null) responseText = webhookResponse.get("response");
                    if (responseText != null) {
                        log.info("✅ Webhook responded successfully for rule: {}", rule.getId());
                        return responseText.toString();
                    }
                }
                return (String) actionData.getOrDefault("defaultResponse",
                    "Yêu cầu đã được gửi thành công.");
            }

            // All attempts failed — move to dead letter queue
            saveToDeadLetter(rule, webhookUrl, payload, attemptsMade, lastError);
            return (String) actionData.getOrDefault("errorResponse",
                "Rất tiếc, có lỗi xảy ra khi xử lý yêu cầu. Vui lòng thử lại sau.");

        } catch (Exception e) {
            log.error("❌ Webhook call failed for rule {}: {}", rule.getId(), e.getMessage());
            return (String) actionData.getOrDefault("errorResponse",
                "Rất tiếc, có lỗi xảy ra khi xử lý yêu cầu. Vui lòng thử lại sau.");
        }
    }

    /**
     * Validate webhook destination URL to block SSRF to loopback, link-local,
     * private/site-local, multicast, or non-HTTP(S) schemes.
     */
    void validateWebhookUrl(String rawUrl) {
        if (rawUrl == null || rawUrl.isBlank()) {
            throw new IllegalArgumentException("Webhook URL is blank");
        }
        URI uri;
        try {
            uri = URI.create(rawUrl.trim());
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Invalid webhook URL", e);
        }
        String scheme = uri.getScheme();
        if (scheme == null || (!"http".equalsIgnoreCase(scheme) && !"https".equalsIgnoreCase(scheme))) {
            throw new IllegalArgumentException("Only http and https webhook URLs are allowed");
        }
        String host = uri.getHost();
        if (host == null || host.isBlank()) {
            throw new IllegalArgumentException("Webhook URL is missing a valid host");
        }
        try {
            InetAddress[] addresses = InetAddress.getAllByName(host);
            if (addresses.length == 0) {
                throw new IllegalArgumentException("Could not resolve webhook host");
            }
            for (InetAddress address : addresses) {
                if (isBlockedAddress(address)) {
                    throw new IllegalArgumentException("Webhook URL points to a blocked internal address");
                }
            }
        } catch (IllegalArgumentException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalArgumentException("Could not validate webhook URL host", e);
        }
    }

    private boolean isBlockedAddress(InetAddress address) {
        if (address.isAnyLocalAddress()
                || address.isLoopbackAddress()
                || address.isLinkLocalAddress()
                || address.isSiteLocalAddress()
                || address.isMulticastAddress()) {
            return true;
        }
        byte[] raw = address.getAddress();
        if (raw.length == 16) {
            int first = raw[0] & 0xFF;
            return (first & 0xFE) == 0xFC;
        }
        return false;
    }

    /**
     * Perform a single webhook HTTP call. Throws on transport/HTTP errors.
     */
    @SuppressWarnings("unchecked")
    private Map<String, Object> callWebhook(String webhookUrl, String bearerToken,
                                            Map<String, Object> payload) {
        return webClient.post()
            .uri(webhookUrl)
            .headers(h -> {
                h.setContentType(MediaType.APPLICATION_JSON);
                if (bearerToken != null && !bearerToken.isBlank()) {
                    h.setBearerAuth(bearerToken);
                }
            })
            .bodyValue(payload)
            .retrieve()
            .bodyToMono(Map.class)
            .timeout(Duration.ofSeconds(10)) // Add timeout to prevent indefinite blocking
            .block(); // Note: This is blocking; should be refactored to fully reactive in future
    }

    /**
     * Retry on transient errors (timeouts, connection issues, 5xx).
     * Do NOT retry on 4xx client errors — the request itself is invalid.
     */
    private boolean isRetryableWebhookError(Exception e) {
        Throwable t = e;
        while (t != null) {
            if (t instanceof WebClientResponseException wce) {
                return wce.getStatusCode().is5xxServerError();
            }
            t = t.getCause();
        }
        return true;
    }

    private void saveToDeadLetter(BotRule rule, String webhookUrl,
                                  Map<String, Object> payload, int attempts, Exception error) {
        try {
            deadLetterRepository.save(BotWebhookDeadLetter.builder()
                .ruleId(rule.getId())
                .botId(rule.getBotId())
                .ruleName(rule.getName())
                .webhookUrl(webhookUrl)
                .payload(toJson(payload))
                .attempts(attempts)
                .lastError(error.getMessage() != null ? error.getMessage() : error.getClass().getName())
                .status("PENDING")
                .build());
            log.error("☠️ Webhook moved to dead letter queue. Rule: {}, URL: {}, attempts: {}",
                    rule.getId(), webhookUrl, attempts);
        } catch (Exception dlqError) {
            log.error("❌ Failed to save webhook dead letter for rule {}: {}", rule.getId(), dlqError.getMessage());
        }
    }

    private String toJson(Object data) {
        try {
            return objectMapper.writeValueAsString(data);
        } catch (JsonProcessingException e) {
            return String.valueOf(data);
        }
    }

    private int getIntConfig(Map<String, Object> config, String key, int defaultValue) {
        Object value = config.get(key);
        if (value instanceof Number n) return n.intValue();
        return defaultValue;
    }

    private long getLongConfig(Map<String, Object> config, String key, long defaultValue) {
        Object value = config.get(key);
        if (value instanceof Number n) return n.longValue();
        return defaultValue;
    }

    /**
     * Process script action - đánh giá biểu thức SpEL đơn giản
     */
    private String processScriptAction(BotRule rule, ConversationContext context) throws JsonProcessingException {
        Map<String, Object> actionData = objectMapper.readValue(rule.getAction(), Map.class);
        String script = (String) actionData.get("script");

        if (script == null || script.isBlank()) {
            log.warn("⚠️ Script rule {} has no 'script' in action config", rule.getId());
            return (String) actionData.getOrDefault("defaultResponse",
                "Yêu cầu đang được xử lý...");
        }
        if (script.length() > MAX_SCRIPT_LENGTH) {
            log.warn("⚠️ Script rule {} exceeds max length ({} > {})", rule.getId(), script.length(), MAX_SCRIPT_LENGTH);
            return (String) actionData.getOrDefault("errorResponse",
                "Rất tiếc, lỗi xử lý kịch bản. Vui lòng liên hệ hỗ trợ.");
        }

        try {
            // Build SpEL evaluation context with conversation variables
            // Use SimpleEvaluationContext for security (read-only, no class loader access)
            EvaluationContext evalContext = SimpleEvaluationContext
                .forReadOnlyDataBinding()
                .withInstanceMethods()
                .build();
            evalContext.setVariable("userId", context.getUserId());
            evalContext.setVariable("botId", context.getBotId());
            evalContext.setVariable("platform", context.getPlatform());
            evalContext.setVariable("sessionId", context.getSessionId());
            evalContext.setVariable("messageCount", context.getMessageCount());
            evalContext.setVariable("lastIntent", context.getLastIntent());
            if (context.getMetadata() != null) {
                context.getMetadata().forEach(evalContext::setVariable);
            }

            Object result = spelParser.parseExpression(script).getValue(evalContext);
            log.info("✅ Script executed for rule {}: result={}", rule.getId(), result);

            if (result == null) {
                return (String) actionData.getOrDefault("defaultResponse", "Yêu cầu đã được xử lý.");
            }
            String text = result.toString();
            return text.length() > MAX_SCRIPT_RESULT_LENGTH
                ? text.substring(0, MAX_SCRIPT_RESULT_LENGTH)
                : text;

        } catch (Exception e) {
            log.error("❌ Script execution failed for rule {}: {}", rule.getId(), e.getMessage());
            return (String) actionData.getOrDefault("errorResponse",
                "Rất tiếc, lỗi xử lý kịch bản. Vui lòng liên hệ hỗ trợ.");
        }
    }

    /**
     * Replace variables in response text — null-safe: nếu context field là null sẽ dùng chuỗi rỗng.
     */
    private String replaceVariables(String text, ConversationContext context) {
        if (text == null) return "";
        String result = text;

        // Replace common variables — dùng Objects.toString để tránh NPE khi field null
        result = result.replace("{{user_name}}", Objects.toString(context.getUserId(), ""));
        result = result.replace("{{bot_name}}", Objects.toString(context.getBotId(), ""));
        result = result.replace("{{platform}}", Objects.toString(context.getPlatform(), ""));

        // Replace metadata variables
        if (context.getMetadata() != null) {
            for (Map.Entry<String, Object> entry : context.getMetadata().entrySet()) {
                String placeholder = "{{" + entry.getKey() + "}}";
                String value = entry.getValue() != null ? entry.getValue().toString() : "";
                result = result.replace(placeholder, value);
            }
        }

        return result;
    }

    // Result class
    @lombok.Data
    @lombok.Builder
    @lombok.NoArgsConstructor
    @lombok.AllArgsConstructor
    public static class RuleEvaluationResult {
        private boolean matched;
        private BotRule rule;
        private String response;
        private BotRule.RuleType ruleType;
        private Map<String, Object> metadata;
    }
}
