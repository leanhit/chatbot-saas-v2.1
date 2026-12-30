package com.chatbot.core.penny.rules;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Response Template Manager - Quản lý templates phản hồi tùy chỉnh
 */
@Service
@Slf4j
public class ResponseTemplateManager {

    private final ResponseTemplateRepository responseTemplateRepository;
    private final ObjectMapper objectMapper;

    public ResponseTemplateManager(ResponseTemplateRepository responseTemplateRepository,
                                  ObjectMapper objectMapper) {
        this.responseTemplateRepository = responseTemplateRepository;
        this.objectMapper = objectMapper;
    }

    /**
     * Create new response template
     */
    @Transactional("messageTransactionManager")
    public ResponseTemplate createTemplate(UUID botId, String name, String description, String intent,
                                           String templateText, ResponseTemplate.TemplateType templateType,
                                           String language, Integer priority, Map<String, Object> variables,
                                           List<Map<String, Object>> quickReplies, String createdBy) {
        return createTemplate(botId, name, description, intent, templateText, templateType,
                language, priority, variables, quickReplies, null, null, null, createdBy);
    }

    /**
     * Create new response template (quick-reply fields).
     */
    @Transactional("messageTransactionManager")
    public ResponseTemplate createTemplate(UUID botId, String name, String description, String intent,
                                           String templateText, ResponseTemplate.TemplateType templateType,
                                           String language, Integer priority, Map<String, Object> variables,
                                           List<Map<String, Object>> quickReplies,
                                           String shortcut, String category, String scope, String createdBy) {
        
        log.info("📝 Creating new response template: {} for bot: {}", name, botId);
        
        // Check if template name already exists
        if (responseTemplateRepository.existsByBotIdAndNameAndIsActiveTrue(botId, name)) {
            throw new IllegalArgumentException("Template with name '" + name + "' already exists for this bot");
        }
        
        ResponseTemplate template = ResponseTemplate.builder()
                .id(UUID.randomUUID())
                .botId(botId)
                .name(name)
                .description(description)
                .intent(intent)
                .templateText(templateText)
                .templateType(templateType)
                .language(language != null ? language : "vi")
                .priority(priority != null ? priority : 0)
                .isActive(true)
                .shortcut(shortcut)
                .category(category)
                .scope(scope != null ? scope : "BOT")
                .createdBy(createdBy)
                .build();
        
        // Serialize complex fields
        try {
            if (variables != null) {
                template.setVariables(objectMapper.writeValueAsString(variables));
            }
            if (quickReplies != null) {
                template.setQuickReplies(objectMapper.writeValueAsString(quickReplies));
            }
        } catch (JsonProcessingException e) {
            log.error("❌ Error serializing template data: {}", e.getMessage(), e);
            throw new IllegalArgumentException("Invalid template data format", e);
        }
        
        ResponseTemplate savedTemplate = responseTemplateRepository.save(template);
        log.info("✅ Response template created successfully: {} (ID: {})", savedTemplate.getName(), savedTemplate.getId());
        
        return savedTemplate;
    }

    /**
     * Update existing response template
     */
    @Transactional("messageTransactionManager")
    public ResponseTemplate updateTemplate(UUID templateId, String name, String description, String intent,
                                         String templateText, ResponseTemplate.TemplateType templateType,
                                         String language, Integer priority, Boolean isActive, 
                                         Map<String, Object> variables, List<Map<String, Object>> quickReplies,
                                         String updatedBy) {
        return updateTemplate(templateId, name, description, intent, templateText, templateType,
                language, priority, isActive, variables, quickReplies, null, null, null, updatedBy);
    }

    /**
     * Update existing response template (quick-reply fields; null = giữ nguyên).
     */
    @Transactional("messageTransactionManager")
    public ResponseTemplate updateTemplate(UUID templateId, String name, String description, String intent,
                                         String templateText, ResponseTemplate.TemplateType templateType,
                                         String language, Integer priority, Boolean isActive,
                                         Map<String, Object> variables, List<Map<String, Object>> quickReplies,
                                         String shortcut, String category, String scope, String updatedBy) {
        return updateTemplateInternal(null, templateId, name, description, intent, templateText, templateType,
                language, priority, isActive, variables, quickReplies, shortcut, category, scope, updatedBy);
    }

    @Transactional("messageTransactionManager")
    public ResponseTemplate updateTemplate(UUID botId, UUID templateId, String name, String description, String intent,
                                         String templateText, ResponseTemplate.TemplateType templateType,
                                         String language, Integer priority, Boolean isActive,
                                         Map<String, Object> variables, List<Map<String, Object>> quickReplies,
                                         String shortcut, String category, String scope, String updatedBy) {
        return updateTemplateInternal(botId, templateId, name, description, intent, templateText, templateType,
                language, priority, isActive, variables, quickReplies, shortcut, category, scope, updatedBy);
    }

    private ResponseTemplate updateTemplateInternal(UUID botId, UUID templateId, String name, String description, String intent,
                                         String templateText, ResponseTemplate.TemplateType templateType,
                                         String language, Integer priority, Boolean isActive,
                                         Map<String, Object> variables, List<Map<String, Object>> quickReplies,
                                         String shortcut, String category, String scope, String updatedBy) {
        
        log.info("🔄 Updating response template: {}", templateId);
        
        ResponseTemplate template = findTemplate(botId, templateId);
        
        // Update fields
        if (name != null && !name.trim().isEmpty()) {
            template.setName(name);
        }
        if (description != null) {
            template.setDescription(description);
        }
        if (intent != null) {
            template.setIntent(intent);
        }
        if (templateText != null) {
            template.setTemplateText(templateText);
        }
        if (templateType != null) {
            template.setTemplateType(templateType);
        }
        if (language != null) {
            template.setLanguage(language);
        }
        if (priority != null) {
            template.setPriority(priority);
        }
        if (isActive != null) {
            template.setIsActive(isActive);
        }
        if (shortcut != null) {
            template.setShortcut(shortcut.isBlank() ? null : shortcut.trim());
        }
        if (category != null) {
            template.setCategory(category.isBlank() ? null : category.trim());
        }
        if (scope != null) {
            template.setScope(scope);
        }
        
        // Update complex fields
        try {
            if (variables != null) {
                template.setVariables(objectMapper.writeValueAsString(variables));
            }
            if (quickReplies != null) {
                template.setQuickReplies(objectMapper.writeValueAsString(quickReplies));
            }
        } catch (JsonProcessingException e) {
            log.error("❌ Error serializing template data: {}", e.getMessage(), e);
            throw new IllegalArgumentException("Invalid template data format", e);
        }
        
        template.setUpdatedBy(updatedBy);
        
        ResponseTemplate updatedTemplate = responseTemplateRepository.save(template);
        log.info("✅ Response template updated successfully: {}", updatedTemplate.getId());
        
        return updatedTemplate;
    }

    /**
     * Delete template (soft delete)
     */
    @Transactional("messageTransactionManager")
    public boolean deleteTemplate(UUID templateId, String deletedBy) {
        return deleteTemplate(null, templateId, deletedBy);
    }

    @Transactional("messageTransactionManager")
    public boolean deleteTemplate(UUID botId, UUID templateId, String deletedBy) {
        log.info("🗑️ Deleting response template: {} by: {}", templateId, deletedBy);
        
        try {
            if (botId == null) {
                responseTemplateRepository.softDeleteTemplate(templateId);
            } else if (responseTemplateRepository.softDeleteTemplateForBot(templateId, botId) == 0) {
                return false;
            }
            log.info("✅ Response template deleted successfully: {}", templateId);
            return true;
        } catch (Exception e) {
            log.error("❌ Error deleting response template {}: {}", templateId, e.getMessage(), e);
            return false;
        }
    }

    /**
     * Get templates for bot
     */
    public List<ResponseTemplate> getTemplatesForBot(UUID botId) {
        return responseTemplateRepository.findByBotIdAndIsActiveTrueOrderByPriorityDesc(botId);
    }

    /**
     * Get templates by intent
     */
    public List<ResponseTemplate> getTemplatesByIntent(UUID botId, String intent) {
        return responseTemplateRepository.findByBotIdAndIntentAndIsActiveTrueOrderByPriorityDesc(botId, intent);
    }

    /**
     * Get templates by intent and language
     */
    public List<ResponseTemplate> getTemplatesByIntentAndLanguage(UUID botId, String intent, String language) {
        return responseTemplateRepository.findByBotIdAndIntentAndLanguageAndIsActiveTrueOrderByPriorityDesc(botId, intent, language);
    }

    /**
     * Get best matching template for intent
     */
    public ResponseTemplate getBestTemplate(UUID botId, String intent, String language) {
        List<ResponseTemplate> templates = getTemplatesByIntentAndLanguage(botId, intent, language);
        
        if (templates.isEmpty()) {
            // Try fallback to default language
            templates = getTemplatesByIntentAndLanguage(botId, intent, "vi");
        }
        
        if (templates.isEmpty()) {
            return null;
        }
        
        // Return highest priority template
        return templates.get(0);
    }

    /**
     * Search quick replies cho composer.
     */
    public List<ResponseTemplate> searchQuickReplies(UUID botId, String category,
                                                     String language, String scope, String query) {
        String q = (query != null && !query.isBlank()) ? query.trim() : null;
        return responseTemplateRepository.searchQuickReplies(botId,
                (category != null && !category.isBlank()) ? category : null,
                (language != null && !language.isBlank()) ? language : null,
                (scope != null && !scope.isBlank()) ? scope : null,
                q);
    }

    private ResponseTemplate findTemplate(UUID botId, UUID templateId) {
        return (botId == null
                ? responseTemplateRepository.findById(templateId)
                : responseTemplateRepository.findByIdAndBotId(templateId, botId))
                .orElseThrow(() -> new IllegalArgumentException("Template not found: " + templateId));
    }

    /**
     * Render template với typed variables — KHÔNG tăng usageCount
     * (dùng cho composer preview / insert).
     */
    public String renderTemplate(UUID templateId, Map<String, Object> variables) {
        return renderTemplate(null, templateId, variables);
    }

    public String renderTemplate(UUID botId, UUID templateId, Map<String, Object> variables) {
        ResponseTemplate template = findTemplate(botId, templateId);
        if (!template.getIsActive()) {
            throw new IllegalArgumentException("Template is not active: " + templateId);
        }
        validateTypedVariables(template, variables);
        return template.processTemplate(variables);
    }

    /**
     * Validate giá trị variables theo type khai báo trong biến `variables` JSON.
     * Format hỗ trợ: {"varName": {"type": "string|number|boolean|date", ...}}
     * hoặc list [{"name": "...", "type": "..."}]. Nếu không có type → bỏ qua (backward compat).
     */
    private void validateTypedVariables(ResponseTemplate template, Map<String, Object> values) {
        if (template.getVariables() == null || template.getVariables().isBlank() || values == null) {
            return;
        }
        try {
            Object parsed = objectMapper.readValue(template.getVariables(), Object.class);
            Map<String, String> types = new java.util.HashMap<>();
            if (parsed instanceof Map<?, ?> map) {
                for (Map.Entry<?, ?> e : map.entrySet()) {
                    if (e.getValue() instanceof Map<?, ?> def && def.get("type") != null) {
                        types.put(String.valueOf(e.getKey()), String.valueOf(def.get("type")));
                    }
                }
            } else if (parsed instanceof List<?> list) {
                for (Object item : list) {
                    if (item instanceof Map<?, ?> def && def.get("name") != null && def.get("type") != null) {
                        types.put(String.valueOf(def.get("name")), String.valueOf(def.get("type")));
                    }
                }
            }
            for (Map.Entry<String, String> e : types.entrySet()) {
                Object value = values.get(e.getKey());
                if (value == null) continue;
                boolean ok = switch (e.getValue().toLowerCase()) {
                    case "string" -> value instanceof String;
                    case "number" -> value instanceof Number;
                    case "boolean" -> value instanceof Boolean;
                    case "date" -> value instanceof String s && isIsoDateTime(s);
                    default -> throw new IllegalArgumentException(
                            "Unsupported variable type '" + e.getValue() + "' for variable '" + e.getKey() + "'");
                };
                if (!ok) {
                    throw new IllegalArgumentException(
                            "Variable '" + e.getKey() + "' expects type " + e.getValue() + " but got " + value.getClass().getSimpleName());
                }
            }
        } catch (JsonProcessingException ex) {
            // variables JSON lỗi → bỏ qua validation, không chặn render
            log.debug("Skip typed variable validation for template {}: {}", template.getId(), ex.getMessage());
        }
    }

    private boolean isIsoDateTime(String s) {
        try {
            java.time.LocalDateTime.parse(s);
            return true;
        } catch (Exception e) {
            try {
                java.time.OffsetDateTime.parse(s);
                return true;
            } catch (Exception e2) {
                return false;
            }
        }
    }

    /**
     * Process template with variables
     */
    public TemplateProcessResult processTemplate(UUID templateId, Map<String, Object> variables) {
        return processTemplate(null, templateId, variables);
    }

    public TemplateProcessResult processTemplate(UUID botId, UUID templateId, Map<String, Object> variables) {
        ResponseTemplate template = findTemplate(botId, templateId);
        
        if (!template.getIsActive()) {
            throw new IllegalArgumentException("Template is not active: " + templateId);
        }
        validateTypedVariables(template, variables);
        
        // Increment usage count
        template.incrementUsageCount();
        responseTemplateRepository.save(template);
        
        // Process template text
        String processedText = template.processTemplate(variables);
        
        // Parse quick replies and attachments
        List<Map<String, Object>> quickReplies = null;
        List<Map<String, Object>> attachments = null;
        
        try {
            if (template.getQuickReplies() != null) {
                quickReplies = objectMapper.readValue(template.getQuickReplies(), List.class);
            }
            if (template.getAttachments() != null) {
                attachments = objectMapper.readValue(template.getAttachments(), List.class);
            }
        } catch (JsonProcessingException e) {
            log.error("❌ Error parsing template metadata: {}", e.getMessage(), e);
        }
        
        return TemplateProcessResult.builder()
                .templateId(templateId)
                .response(processedText)
                .templateType(template.getTemplateType())
                .quickReplies(quickReplies)
                .attachments(attachments)
                .language(template.getLanguage())
                .build();
    }

    /**
     * Get template statistics
     */
    public TemplateStatistics getTemplateStatistics(UUID botId) {
        List<ResponseTemplate> templates = getTemplatesForBot(botId);
        
        long totalTemplates = templates.size();
        long totalUsage = templates.stream().mapToLong(ResponseTemplate::getUsageCount).sum();
        
        Map<String, Long> usageByIntent = templates.stream()
                .collect(java.util.stream.Collectors.groupingBy(
                        ResponseTemplate::getIntent,
                        java.util.stream.Collectors.summingLong(ResponseTemplate::getUsageCount)
                ));
        
        return TemplateStatistics.builder()
                .totalTemplates(totalTemplates)
                .totalUsage(totalUsage)
                .usageByIntent(usageByIntent)
                .mostUsedTemplates(responseTemplateRepository.findMostUsedTemplates(botId))
                .build();
    }

    // Result classes
    @lombok.Data
    @lombok.Builder
    @lombok.NoArgsConstructor
    @lombok.AllArgsConstructor
    public static class TemplateProcessResult {
        private UUID templateId;
        private String response;
        private ResponseTemplate.TemplateType templateType;
        private List<Map<String, Object>> quickReplies;
        private List<Map<String, Object>> attachments;
        private String language;
        private Map<String, Object> metadata;
    }

    @lombok.Data
    @lombok.Builder
    @lombok.NoArgsConstructor
    @lombok.AllArgsConstructor
    public static class TemplateStatistics {
        private long totalTemplates;
        private long totalUsage;
        private Map<String, Long> usageByIntent;
        private List<ResponseTemplate> mostUsedTemplates;
    }
}
