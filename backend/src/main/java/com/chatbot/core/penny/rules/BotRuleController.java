package com.chatbot.core.penny.rules;

import com.chatbot.core.kernel.tenant.TenantContext;
import com.chatbot.core.kernel.tenant.TenantPermissionValidator;
import com.chatbot.core.kernel.tenant.exception.InsufficientPermissionException;
import com.chatbot.core.penny.repository.PennyBotRepository;
import com.chatbot.core.penny.model.PennyBot;
import com.chatbot.core.penny.rules.dto.CreateBotRuleRequest;
import com.chatbot.core.penny.rules.dto.UpdateBotRuleRequest;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import com.chatbot.shared.dto.ApiResponse;

/**
 * Bot Rule Controller - API quản lý rules tùy chỉnh cho bot
 */
@RestController
@RequestMapping("/api/penny/bots/{botId}/rules")
@Slf4j
public class BotRuleController {

    private final BotRuleManager botRuleManager;
    private final TenantPermissionValidator tenantPermissionValidator;
    private final PennyBotRepository pennyBotRepository;

    public BotRuleController(BotRuleManager botRuleManager, TenantPermissionValidator tenantPermissionValidator, PennyBotRepository pennyBotRepository) {
        this.botRuleManager = botRuleManager;
        this.tenantPermissionValidator = tenantPermissionValidator;
        this.pennyBotRepository = pennyBotRepository;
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

    private void validateBotBelongsToTenant(UUID botId, Long tenantId) {
        PennyBot bot = pennyBotRepository.findByIdAndTenantId(botId, tenantId)
            .orElseThrow(() -> new IllegalArgumentException("Bot not found or does not belong to your tenant"));
        log.debug("✅ Bot {} validated to belong to tenant {}", botId, tenantId);
    }

    /**
     * Create new rule
     */
    @PostMapping
    public ResponseEntity<ApiResponse<Map<String, Object>>> createRule(
            @PathVariable String botId,
            @Valid @RequestBody CreateBotRuleRequest request,
            Principal principal) {
        
        Long tenantId = getValidatedTenantId();
        String createdBy = principal.getName();
        validateOwnerOrEditor(tenantId, createdBy, "create rules");
        
        UUID botUuid = UUID.fromString(botId);
        validateBotBelongsToTenant(botUuid, tenantId);
        
        try {
            BotRule rule = botRuleManager.createRule(
                botUuid,
                request.ruleName(),
                request.description(),
                request.condition(),
                request.action(),
                request.ruleType(),
                request.triggerType(),
                request.triggerValue(),
                request.priority(),
                createdBy
            );
            
            return ResponseEntity.ok(ApiResponse.success(Map.of(
                "ruleId", rule.getId().toString(),
                "name", rule.getName(),
                "ruleType", rule.getRuleType().name(),
                "triggerType", rule.getTriggerType().name(),
                "triggerValue", rule.getTriggerValue(),
                "priority", rule.getPriority(),
                "isActive", rule.getIsActive(),
                "message", "Rule created successfully"
            )));
            
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(ApiResponse.error("Request failed", Map.of(
                "error", "Request failed"
            )));
        } catch (Exception e) {
            log.error("❌ Error creating rule: {}", e.getMessage(), e);
            return ResponseEntity.internalServerError().body(ApiResponse.error("Request failed", Map.of(
                "error", "Internal server error"
            )));
        }
    }

    /**
     * Update existing rule
     */
    @PutMapping("/{ruleId}")
    public ResponseEntity<ApiResponse<Map<String, Object>>> updateRule(
            @PathVariable String botId,
            @PathVariable String ruleId,
            @Valid @RequestBody UpdateBotRuleRequest request,
            Principal principal) {
        
        Long tenantId = getValidatedTenantId();
        String updatedBy = principal.getName();
        validateOwnerOrEditor(tenantId, updatedBy, "update rules");

        UUID botUuid = UUID.fromString(botId);
        validateBotBelongsToTenant(botUuid, tenantId);
        UUID ruleUuid = UUID.fromString(ruleId);
        
        try {
            BotRule rule = botRuleManager.updateRuleForBot(
                botUuid,
                ruleUuid,
                request.ruleName(),
                request.description(),
                request.condition(),
                request.action(),
                request.priority(),
                request.isActive(),
                updatedBy
            );
            
            return ResponseEntity.ok(ApiResponse.success(Map.of(
                "ruleId", rule.getId().toString(),
                "name", rule.getName(),
                "ruleType", rule.getRuleType().name(),
                "triggerType", rule.getTriggerType().name(),
                "triggerValue", rule.getTriggerValue(),
                "priority", rule.getPriority(),
                "isActive", rule.getIsActive(),
                "message", "Rule updated successfully"
            )));
            
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(ApiResponse.error("Request failed", Map.of(
                "error", "Request failed"
            )));
        } catch (Exception e) {
            log.error("❌ Error updating rule: {}", e.getMessage(), e);
            return ResponseEntity.internalServerError().body(ApiResponse.error("Request failed", Map.of(
                "error", "Internal server error"
            )));
        }
    }

    /**
     * Get all rules for bot (including inactive)
     */
    @GetMapping
    public ResponseEntity<ApiResponse<List<Map<String, Object>>>> getRules(@PathVariable String botId) {
        Long tenantId = getValidatedTenantId();
        UUID botUuid = UUID.fromString(botId);
        validateBotBelongsToTenant(botUuid, tenantId);
        
        List<BotRule> rules = botRuleManager.getAllRulesForBot(botUuid);
        
        List<Map<String, Object>> response = rules.stream()
            .map(rule -> {
                Map<String, Object> ruleMap = new java.util.HashMap<>();
                ruleMap.put("ruleId", rule.getId().toString());
                ruleMap.put("name", rule.getName());
                ruleMap.put("description", rule.getDescription());
                ruleMap.put("ruleType", rule.getRuleType().name());
                ruleMap.put("triggerType", rule.getTriggerType().name());
                ruleMap.put("triggerValue", rule.getTriggerValue());
                ruleMap.put("priority", rule.getPriority());
                ruleMap.put("isActive", rule.getIsActive());
                ruleMap.put("executionCount", rule.getExecutionCount());
                ruleMap.put("action", rule.getAction());
                ruleMap.put("condition", rule.getCondition());
                ruleMap.put("createdAt", rule.getCreatedAt().toString());
                ruleMap.put("updatedAt", rule.getUpdatedAt().toString());
                return ruleMap;
            })
            .collect(Collectors.toList());
        
        return ResponseEntity.ok(ApiResponse.success(response));
    }

    /**
     * Get rules by trigger type
     */
    @GetMapping("/by-type/{triggerType}")
    public ResponseEntity<ApiResponse<List<Map<String, Object>>>> getRulesByType(
            @PathVariable String botId,
            @PathVariable String triggerType) {
        
        Long tenantId = getValidatedTenantId();
        UUID botUuid = UUID.fromString(botId);
        validateBotBelongsToTenant(botUuid, tenantId);
        BotRule.TriggerType type = BotRule.TriggerType.valueOf(triggerType.toUpperCase());
        
        List<BotRule> rules = botRuleManager.getRulesByType(botUuid, type);
        
        List<Map<String, Object>> response = rules.stream()
            .map(rule -> {
                Map<String, Object> ruleMap = new java.util.HashMap<>();
                ruleMap.put("ruleId", rule.getId().toString());
                ruleMap.put("name", rule.getName());
                ruleMap.put("description", rule.getDescription());
                ruleMap.put("triggerValue", rule.getTriggerValue());
                ruleMap.put("priority", rule.getPriority());
                ruleMap.put("isActive", rule.getIsActive());
                ruleMap.put("executionCount", rule.getExecutionCount());
                return ruleMap;
            })
            .collect(Collectors.toList());
        
        return ResponseEntity.ok(ApiResponse.success(response));
    }

    /**
     * Delete rule
     */
    @DeleteMapping("/{ruleId}")
    public ResponseEntity<ApiResponse<Map<String, String>>> deleteRule(
            @PathVariable String botId,
            @PathVariable String ruleId,
            Principal principal) {
        
        Long tenantId = getValidatedTenantId();
        String deletedBy = principal.getName();
        validateOwnerOrEditor(tenantId, deletedBy, "delete rules");

        UUID botUuid = UUID.fromString(botId);
        validateBotBelongsToTenant(botUuid, tenantId);
        UUID ruleUuid = UUID.fromString(ruleId);
        
        boolean success = botRuleManager.deleteRuleForBot(botUuid, ruleUuid, deletedBy);
        
        if (success) {
            return ResponseEntity.ok(ApiResponse.success(Map.of(
                "message", "Rule deleted successfully",
                "ruleId", ruleId
            )));
        } else {
            return ResponseEntity.badRequest().body(ApiResponse.error("Request failed", Map.of(
                "error", "Failed to delete rule",
                "ruleId", ruleId
            )));
        }
    }

    /**
     * Test rule with sample data
     */
    @PostMapping("/{ruleId}/test")
    public ResponseEntity<ApiResponse<Map<String, Object>>> testRule(
            @PathVariable String botId,
            @PathVariable String ruleId,
            @RequestBody Map<String, Object> testData) {
        
        Long tenantId = getValidatedTenantId();
        UUID botUuid = UUID.fromString(botId);
        validateBotBelongsToTenant(botUuid, tenantId);
        UUID ruleUuid = UUID.fromString(ruleId);
        
        try {
            // Get rule (including inactive rules for testing)
            List<BotRule> rules = botRuleManager.getAllRulesForBot(UUID.fromString(botId));
            BotRule rule = rules.stream()
                .filter(r -> r.getId().equals(ruleUuid))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Rule not found"));
            
            // Create mock context
            com.chatbot.core.penny.context.ConversationContext mockContext = 
                com.chatbot.core.penny.context.ConversationContext.builder()
                    .contextId("test")
                    .botId(botId)
                    .userId("test-user")
                    .platform("test")
                    .metadata((Map<String, Object>) testData.getOrDefault("context", Map.of()))
                    .build();
            
            // Test rule matching
            boolean matches = rule.matchesTrigger(
                (String) testData.get("intent"),
                (String) testData.get("message"),
                mockContext.getMetadata()
            );
            
            Map<String, Object> result = Map.of(
                "ruleId", ruleId,
                "ruleName", rule.getName(),
                "matches", matches,
                "testData", testData
            );
            
            return ResponseEntity.ok(ApiResponse.success(result));
            
        } catch (Exception e) {
            log.error("❌ Error testing rule: {}", e.getMessage(), e);
            return ResponseEntity.internalServerError().body(ApiResponse.error("Request failed", Map.of(
                "error", "Error testing rule"
            )));
        }
    }

    /**
     * Get rule statistics
     */
    @GetMapping("/statistics")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getRuleStatistics(@PathVariable String botId) {
        Long tenantId = getValidatedTenantId();
        UUID botUuid = UUID.fromString(botId);
        validateBotBelongsToTenant(botUuid, tenantId);
        
        List<BotRule> rules = botRuleManager.getRulesForBot(botUuid);
        
        long totalRules = rules.size();
        long activeRules = rules.stream().mapToLong(r -> r.getIsActive() ? 1 : 0).sum();
        long totalExecutions = rules.stream().mapToLong(BotRule::getExecutionCount).sum();
        
        Map<String, Long> rulesByType = rules.stream()
            .collect(Collectors.groupingBy(
                r -> r.getRuleType().name(),
                Collectors.counting()
            ));
        
        Map<String, Long> rulesByTriggerType = rules.stream()
            .collect(Collectors.groupingBy(
                r -> r.getTriggerType().name(),
                Collectors.counting()
            ));
        
        return ResponseEntity.ok(ApiResponse.success(Map.of(
            "totalRules", totalRules,
            "activeRules", activeRules,
            "totalExecutions", totalExecutions,
            "rulesByType", rulesByType,
            "rulesByTriggerType", rulesByTriggerType
        )));
    }

    /**
     * Import rules from CSV file
     * CSV format: name,description,ruleType,triggerType,triggerValue,condition,action,priority,isActive
     */
    @PostMapping("/import/csv")
    public ResponseEntity<ApiResponse<Map<String, Object>>> importRulesFromCSV(
            @PathVariable String botId,
            @RequestParam("file") org.springframework.web.multipart.MultipartFile file,
            Principal principal) {
        
        Long tenantId = getValidatedTenantId();
        String createdBy = principal.getName();
        validateOwnerOrEditor(tenantId, createdBy, "import rules");
        
        UUID botUuid = UUID.fromString(botId);
        validateBotBelongsToTenant(botUuid, tenantId);
        
        try {
            if (file.isEmpty()) {
                return ResponseEntity.badRequest().body(ApiResponse.error("Request failed", Map.of(
                    "error", "File is empty"
                )));
            }
            
            String csvContent = new String(file.getBytes(), java.nio.charset.StandardCharsets.UTF_8);
            String[] lines = csvContent.split("\n");
            
            int importedCount = 0;
            int failedCount = 0;
            java.util.List<String> errors = new java.util.ArrayList<>();
            
            // Skip header row (assuming first row is header)
            for (int i = 1; i < lines.length; i++) {
                String line = lines[i].trim();
                if (line.isEmpty()) continue;
                
                String[] columns = line.split(",", -1); // -1 to keep empty trailing columns
                
                if (columns.length < 3) {
                    failedCount++;
                    errors.add("Line " + (i + 1) + ": Insufficient columns");
                    continue;
                }
                
                try {
                    String name = columns[0].trim();
                    String description = columns.length > 1 ? columns[1].trim() : "";
                    String ruleTypeStr = columns.length > 2 ? columns[2].trim() : "RESPONSE";
                    String triggerTypeStr = columns.length > 3 ? columns[3].trim() : "INTENT";
                    String triggerValue = columns.length > 4 ? columns[4].trim() : "";
                    String condition = columns.length > 5 ? columns[5].trim() : "";
                    String action = columns.length > 6 ? columns[6].trim() : "";
                    String priorityStr = columns.length > 7 ? columns[7].trim() : "0";
                    String isActiveStr = columns.length > 8 ? columns[8].trim() : "true";
                    
                    BotRule.RuleType ruleType = BotRule.RuleType.valueOf(ruleTypeStr.toUpperCase());
                    BotRule.TriggerType triggerType = BotRule.TriggerType.valueOf(triggerTypeStr.toUpperCase());
                    Integer priority = Integer.parseInt(priorityStr);
                    Boolean isActive = Boolean.parseBoolean(isActiveStr);
                    
                    botRuleManager.createRule(
                        botUuid,
                        name,
                        description,
                        condition,
                        action,
                        ruleType,
                        triggerType,
                        triggerValue,
                        priority,
                        createdBy
                    );
                    
                    importedCount++;
                } catch (Exception e) {
                    failedCount++;
                    errors.add("Line " + (i + 1) + ": " + e.getMessage());
                    log.warn("⚠️ Failed to import rule from line {}: {}", i + 1, e.getMessage());
                }
            }
            
            return ResponseEntity.ok(ApiResponse.success(Map.of(
                "message", "CSV import completed",
                "importedCount", importedCount,
                "failedCount", failedCount,
                "totalLines", lines.length - 1,
                "errors", errors
            )));
            
        } catch (Exception e) {
            log.error("❌ Error importing rules from CSV: {}", e.getMessage(), e);
            return ResponseEntity.internalServerError().body(ApiResponse.error("Request failed", Map.of(
                "error", "Error importing CSV"
            )));
        }
    }

    /**
     * Export rules to CSV file
     * CSV format: name,description,ruleType,triggerType,triggerValue,condition,action,priority,isActive
     */
    @GetMapping("/export/csv")
    public ResponseEntity<byte[]> exportRulesToCSV(@PathVariable String botId) {
        Long tenantId = getValidatedTenantId();
        UUID botUuid = UUID.fromString(botId);
        validateBotBelongsToTenant(botUuid, tenantId);
        
        try {
            List<BotRule> rules = botRuleManager.getAllRulesForBot(botUuid);
            
            // Build CSV content
            StringBuilder csvBuilder = new StringBuilder();
            
            // Header
            csvBuilder.append("name,description,ruleType,triggerType,triggerValue,condition,action,priority,isActive\n");
            
            // Data rows
            for (BotRule rule : rules) {
                csvBuilder.append(escapeCSV(rule.getName())).append(",");
                csvBuilder.append(escapeCSV(rule.getDescription())).append(",");
                csvBuilder.append(rule.getRuleType().name()).append(",");
                csvBuilder.append(rule.getTriggerType().name()).append(",");
                csvBuilder.append(escapeCSV(rule.getTriggerValue())).append(",");
                csvBuilder.append(escapeCSV(rule.getCondition())).append(",");
                csvBuilder.append(escapeCSV(rule.getAction())).append(",");
                csvBuilder.append(rule.getPriority()).append(",");
                csvBuilder.append(rule.getIsActive()).append("\n");
            }
            
            byte[] csvBytes = csvBuilder.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8);
            
            return ResponseEntity.ok()
                .header("Content-Type", "text/csv")
                .header("Content-Disposition", "attachment; filename=\"rules_" + botId + ".csv\"")
                .body(csvBytes);
            
        } catch (Exception e) {
            log.error("❌ Error exporting rules to CSV: {}", e.getMessage(), e);
            return ResponseEntity.internalServerError().build();
        }
    }

    /**
     * Escape CSV value (handle quotes, commas, newlines)
     */
    private String escapeCSV(String value) {
        if (value == null) return "";
        
        // If value contains comma, quote, or newline, wrap in quotes and escape quotes
        if (value.contains(",") || value.contains("\"") || value.contains("\n")) {
            return "\"" + value.replace("\"", "\"\"") + "\"";
        }
        
        return value;
    }
}
