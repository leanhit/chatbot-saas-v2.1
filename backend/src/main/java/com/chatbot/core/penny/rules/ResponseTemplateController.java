package com.chatbot.core.penny.rules;

import com.chatbot.core.kernel.tenant.exception.InsufficientPermissionException;
import com.chatbot.core.kernel.tenant.TenantPermissionValidator;
import com.chatbot.core.penny.model.PennyBot;
import com.chatbot.core.penny.repository.PennyBotRepository;
import com.chatbot.core.penny.rules.dto.CreateResponseTemplateRequest;
import com.chatbot.core.penny.rules.dto.QuickReplyResponse;
import com.chatbot.core.penny.rules.dto.UpdateResponseTemplateRequest;
import com.chatbot.core.kernel.tenant.TenantContext;
import com.chatbot.shared.exceptions.ResourceNotFoundException;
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
 * Response Template Controller - API quản lý templates phản hồi tùy chỉnh
 */
@RestController
@RequestMapping("/api/penny/bots/{botId}/templates")
@Slf4j
public class ResponseTemplateController {

    private final ResponseTemplateManager responseTemplateManager;
    private final PennyBotRepository pennyBotRepository;
    private final com.chatbot.core.kernel.tenant.TenantPermissionValidator permissionValidator;

    public ResponseTemplateController(ResponseTemplateManager responseTemplateManager,
                                      PennyBotRepository pennyBotRepository,
                                      com.chatbot.core.kernel.tenant.TenantPermissionValidator permissionValidator) {
        this.responseTemplateManager = responseTemplateManager;
        this.pennyBotRepository = pennyBotRepository;
        this.permissionValidator = permissionValidator;
    }

    private void requireOwnerOrEditor() {
        Long tenantId = TenantContext.getTenantId();
        String email = permissionValidator.getCurrentUserEmail();
        if (tenantId == null || email == null || !permissionValidator.isOwnerOrEditor(tenantId, email)) {
            throw new com.chatbot.core.kernel.tenant.exception.InsufficientPermissionException(
                    com.chatbot.shared.exceptions.ErrorCode.INSUFFICIENT_PERMISSION,
                    "Only tenant owner or editor can modify response templates");
        }
    }

    /**
     * Đảm bảo bot thuộc tenant hiện tại — chặn truy cập/sửa bot ngoài tenant.
     */
    private void requireBotAccess(String botId) {
        Long tenantId = TenantContext.getTenantId();
        if (tenantId == null) {
            throw new ResourceNotFoundException("Bot not found");
        }
        UUID botUuid;
        try {
            botUuid = UUID.fromString(botId);
        } catch (IllegalArgumentException e) {
            throw new ResourceNotFoundException("Bot not found");
        }
        PennyBot bot = pennyBotRepository.findByIdAndTenantId(botUuid, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Bot not found"));
        if (!bot.isActive()) {
            throw new ResourceNotFoundException("Bot not found");
        }
    }

    /**
     * Create new response template
     */
    @PostMapping
    public ResponseEntity<ApiResponse<Map<String, Object>>> createTemplate(
            @PathVariable String botId,
            @RequestBody CreateResponseTemplateRequest request,
            Principal principal) {
        requireOwnerOrEditor();
        requireBotAccess(botId);
        // Validate tenant context
        Long tenantId = TenantContext.getTenantId();
        if (tenantId == null) {
            return ResponseEntity.badRequest().body(ApiResponse.error("Request failed", Map.of(
                "error", "Tenant context not found. Please provide X-Tenant-Key header"
            )));
        }
        
        String createdBy = principal.getName();
        UUID botUuid = UUID.fromString(botId);
        
        try {
            ResponseTemplate template = responseTemplateManager.createTemplate(
                botUuid,
                request.getName(),
                request.getDescription(),
                request.getIntent(),
                request.getTemplateText(),
                ResponseTemplate.TemplateType.valueOf(request.getTemplateType()),
                request.getLanguage(),
                request.getPriority(),
                request.getVariables(),
                request.getQuickReplies(),
                request.getShortcut(),
                request.getCategory(),
                request.getScope(),
                createdBy
            );
            
            return ResponseEntity.ok(ApiResponse.success(Map.of(
                "templateId", template.getId().toString(),
                "name", template.getName(),
                "intent", template.getIntent(),
                "templateType", template.getTemplateType().name(),
                "language", template.getLanguage(),
                "priority", template.getPriority(),
                "isActive", template.getIsActive(),
                "message", "Response template created successfully"
            )));
            
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(ApiResponse.error("Request failed", Map.of(
                "error", "Request failed"
            )));
        } catch (Exception e) {
            log.error("❌ Error creating response template: {}", e.getMessage(), e);
            return ResponseEntity.internalServerError().body(ApiResponse.error("Request failed", Map.of(
                "error", "Internal server error"
            )));
        }
    }

    /**
     * Update existing response template
     */
    @PutMapping("/{templateId}")
    public ResponseEntity<ApiResponse<Map<String, Object>>> updateTemplate(
            @PathVariable String botId,
            @PathVariable String templateId,
            @RequestBody UpdateResponseTemplateRequest request,
            Principal principal) {
        requireOwnerOrEditor();
        requireBotAccess(botId);
        String updatedBy = principal.getName();
        UUID botUuid = UUID.fromString(botId);
        UUID templateUuid = UUID.fromString(templateId);
        
        try {
            ResponseTemplate template = responseTemplateManager.updateTemplate(
                botUuid,
                templateUuid,
                request.name(),
                request.description(),
                request.intent(),
                request.templateText(),
                request.templateType() != null ?
                    ResponseTemplate.TemplateType.valueOf(request.templateType()) : null,
                request.language(),
                request.priority(),
                request.isActive(),
                request.variables(),
                request.quickReplies(),
                request.shortcut(),
                request.category(),
                request.scope(),
                updatedBy
            );
            
            return ResponseEntity.ok(ApiResponse.success(Map.of(
                "templateId", template.getId().toString(),
                "name", template.getName(),
                "intent", template.getIntent(),
                "templateType", template.getTemplateType().name(),
                "language", template.getLanguage(),
                "priority", template.getPriority(),
                "isActive", template.getIsActive(),
                "usageCount", template.getUsageCount(),
                "message", "Response template updated successfully"
            )));
            
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(ApiResponse.error("Request failed", Map.of(
                "error", "Request failed"
            )));
        } catch (Exception e) {
            log.error("❌ Error updating response template: {}", e.getMessage(), e);
            return ResponseEntity.internalServerError().body(ApiResponse.error("Request failed", Map.of(
                "error", "Internal server error"
            )));
        }
    }

    /**
     * Get all templates for bot
     */
    @GetMapping
    public ResponseEntity<ApiResponse<List<Map<String, Object>>>> getTemplates(@PathVariable String botId) {
        requireBotAccess(botId);
        UUID botUuid = UUID.fromString(botId);
        
        List<ResponseTemplate> templates = responseTemplateManager.getTemplatesForBot(botUuid);
        
        List<Map<String, Object>> response = templates.stream()
            .map(template -> {
                Map<String, Object> templateMap = new java.util.HashMap<>();
                templateMap.put("templateId", template.getId().toString());
                templateMap.put("name", template.getName());
                templateMap.put("description", template.getDescription());
                templateMap.put("intent", template.getIntent());
                templateMap.put("templateType", template.getTemplateType().name());
                templateMap.put("language", template.getLanguage());
                templateMap.put("priority", template.getPriority());
                templateMap.put("isActive", template.getIsActive());
                templateMap.put("templateText", template.getTemplateText());
                templateMap.put("shortcut", template.getShortcut());
                templateMap.put("category", template.getCategory());
                templateMap.put("scope", template.getScope());
                templateMap.put("usageCount", template.getUsageCount());
                templateMap.put("createdAt", template.getCreatedAt().toString());
                templateMap.put("updatedAt", template.getUpdatedAt().toString());
                return templateMap;
            })
            .collect(Collectors.toList());
        
        return ResponseEntity.ok(ApiResponse.success(response));
    }

    /**
     * Get templates by intent
     */
    @GetMapping("/by-intent/{intent}")
    public ResponseEntity<ApiResponse<List<Map<String, Object>>>> getTemplatesByIntent(
            @PathVariable String botId,
            @PathVariable String intent) {
        requireBotAccess(botId);
        UUID botUuid = UUID.fromString(botId);
        
        List<ResponseTemplate> templates = responseTemplateManager.getTemplatesByIntent(botUuid, intent);
        
        List<Map<String, Object>> response = templates.stream()
            .map(template -> {
                Map<String, Object> templateMap = new java.util.HashMap<>();
                templateMap.put("templateId", template.getId().toString());
                templateMap.put("name", template.getName());
                templateMap.put("intent", template.getIntent());
                templateMap.put("language", template.getLanguage());
                templateMap.put("priority", template.getPriority());
                templateMap.put("usageCount", template.getUsageCount());
                return templateMap;
            })
            .collect(Collectors.toList());
        
        return ResponseEntity.ok(ApiResponse.success(response));
    }

    /**
     * Get best template for intent
     */
    @GetMapping("/best/{intent}")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getBestTemplate(
            @PathVariable String botId,
            @PathVariable String intent,
            @RequestParam(defaultValue = "vi") String language) {
        requireBotAccess(botId);
        UUID botUuid = UUID.fromString(botId);
        
        ResponseTemplate template = responseTemplateManager.getBestTemplate(botUuid, intent, language);
        
        if (template == null) {
            return ResponseEntity.notFound().build();
        }
        
        Map<String, Object> response = new java.util.HashMap<>();
        response.put("templateId", template.getId().toString());
        response.put("name", template.getName());
        response.put("intent", template.getIntent());
        response.put("templateType", template.getTemplateType().name());
        response.put("language", template.getLanguage());
        response.put("priority", template.getPriority());
        response.put("usageCount", template.getUsageCount());
        response.put("templateText", template.getTemplateText());
        
        return ResponseEntity.ok(ApiResponse.success(response));
    }

    /**
     * Process template with variables
     */
    @PostMapping("/{templateId}/process")
    public ResponseEntity<ApiResponse<Map<String, Object>>> processTemplate(
            @PathVariable String botId,
            @PathVariable String templateId,
            @RequestBody Map<String, Object> variables) {
        requireOwnerOrEditor();
        requireBotAccess(botId);
        UUID botUuid = UUID.fromString(botId);
        UUID templateUuid = UUID.fromString(templateId);
        
        try {
            ResponseTemplateManager.TemplateProcessResult result = 
                responseTemplateManager.processTemplate(botUuid, templateUuid, variables);
            
            Map<String, Object> response = new java.util.HashMap<>();
            response.put("templateId", result.getTemplateId().toString());
            response.put("response", result.getResponse());
            response.put("templateType", result.getTemplateType().name());
            response.put("language", result.getLanguage());
            response.put("quickReplies", result.getQuickReplies());
            response.put("attachments", result.getAttachments());
            
            return ResponseEntity.ok(ApiResponse.success(response));
            
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(ApiResponse.error("Request failed", Map.of(
                "error", "Request failed"
            )));
        } catch (Exception e) {
            log.error("❌ Error processing template: {}", e.getMessage(), e);
            return ResponseEntity.internalServerError().body(ApiResponse.error("Request failed", Map.of(
                "error", "Internal server error"
            )));
        }
    }

    /**
     * Delete template
     */
    @DeleteMapping("/{templateId}")
    public ResponseEntity<ApiResponse<Map<String, String>>> deleteTemplate(
            @PathVariable String botId,
            @PathVariable String templateId,
            Principal principal) {
        requireOwnerOrEditor();
        requireBotAccess(botId);
        String deletedBy = principal.getName();
        UUID botUuid = UUID.fromString(botId);
        UUID templateUuid = UUID.fromString(templateId);
        
        boolean success = responseTemplateManager.deleteTemplate(botUuid, templateUuid, deletedBy);
        
        if (success) {
            return ResponseEntity.ok(ApiResponse.success(Map.of(
                "message", "Response template deleted successfully",
                "templateId", templateId
            )));
        } else {
            return ResponseEntity.badRequest().body(ApiResponse.error("Request failed", Map.of(
                "error", "Failed to delete response template",
                "templateId", templateId
            )));
        }
    }

    /**
     * Get template statistics
     */
    @GetMapping("/statistics")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getTemplateStatistics(@PathVariable String botId) {
        requireBotAccess(botId);
        UUID botUuid = UUID.fromString(botId);
        
        ResponseTemplateManager.TemplateStatistics stats = 
            responseTemplateManager.getTemplateStatistics(botUuid);
        
        Map<String, Object> response = new java.util.HashMap<>();
        response.put("totalTemplates", stats.getTotalTemplates());
        response.put("totalUsage", stats.getTotalUsage());
        response.put("usageByIntent", stats.getUsageByIntent());
        
        // Convert most used templates to response format
        List<Map<String, Object>> mostUsed = stats.getMostUsedTemplates().stream()
            .map(template -> {
                Map<String, Object> templateMap = new java.util.HashMap<>();
                templateMap.put("templateId", template.getId().toString());
                templateMap.put("name", template.getName());
                templateMap.put("intent", template.getIntent());
                templateMap.put("usageCount", template.getUsageCount());
                return templateMap;
            })
            .collect(Collectors.toList());
        response.put("mostUsedTemplates", mostUsed);
        
        return ResponseEntity.ok(ApiResponse.success(response));
    }

    /**
     * Preview template with sample variables
     */
    @PostMapping("/{templateId}/preview")
    public ResponseEntity<ApiResponse<Map<String, Object>>> previewTemplate(
            @PathVariable String botId,
            @PathVariable String templateId,
            @RequestBody Map<String, Object> variables) {
        requireBotAccess(botId);
        UUID templateUuid = UUID.fromString(templateId);
        
        try {
            // Get template without incrementing usage
            ResponseTemplate template = responseTemplateManager.getTemplatesForBot(UUID.fromString(botId))
                .stream()
                .filter(t -> t.getId().equals(templateUuid))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Template not found"));
            
            // Process template with variables
            String processedText = template.processTemplate(variables);
            
            return ResponseEntity.ok(ApiResponse.success(Map.of(
                "templateId", templateId,
                "templateName", template.getName(),
                "processedText", processedText,
                "variables", variables
            )));
            
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(ApiResponse.error("Request failed", Map.of(
                "error", "Request failed"
            )));
        } catch (Exception e) {
            log.error("❌ Error previewing template: {}", e.getMessage(), e);
            return ResponseEntity.internalServerError().body(ApiResponse.error("Request failed", Map.of(
                "error", "Internal server error"
            )));
        }
    }

    /**
     * Search quick replies cho composer — filter theo category/language/scope/query.
     * Trả DTO nhẹ (QuickReplyResponse), không tăng usageCount.
     */
    @GetMapping("/search")
    public ResponseEntity<ApiResponse<List<QuickReplyResponse>>> searchQuickReplies(
            @PathVariable String botId,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String language,
            @RequestParam(required = false) String scope,
            @RequestParam(required = false) String q) {
        requireBotAccess(botId);
        UUID botUuid = UUID.fromString(botId);

        List<QuickReplyResponse> result = responseTemplateManager
                .searchQuickReplies(botUuid, category, language, scope, q)
                .stream()
                .map(t -> new QuickReplyResponse(
                        t.getId(), t.getName(), t.getDescription(), t.getShortcut(),
                        t.getCategory(), t.getLanguage(), t.getScope(),
                        t.getTemplateText(), t.getPriority(), t.getUsageCount()))
                .collect(Collectors.toList());
        return ResponseEntity.ok(ApiResponse.success(result));
    }

    /**
     * Render template với typed variables — KHÔNG tăng usageCount.
     * Dùng cho composer preview/insert.
     */
    @PostMapping("/{templateId}/render")
    public ResponseEntity<ApiResponse<Map<String, Object>>> renderTemplate(
            @PathVariable String botId,
            @PathVariable String templateId,
            @RequestBody(required = false) Map<String, Object> variables) {
        requireBotAccess(botId);
        UUID botUuid = UUID.fromString(botId);
        UUID templateUuid = UUID.fromString(templateId);

        try {
            String rendered = responseTemplateManager.renderTemplate(botUuid, templateUuid, variables);
            return ResponseEntity.ok(ApiResponse.success(Map.of(
                "templateId", templateId,
                "renderedText", rendered
            )));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(ApiResponse.error("Request failed", Map.of(
                "error", e.getMessage()
            )));
        } catch (Exception e) {
            log.error("❌ Error rendering template: {}", e.getMessage(), e);
            return ResponseEntity.internalServerError().body(ApiResponse.error("Request failed", Map.of(
                "error", "Internal server error"
            )));
        }
    }
}
