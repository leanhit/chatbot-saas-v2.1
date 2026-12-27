package com.chatbot.core.penny.controller;

import com.chatbot.core.kernel.tenant.TenantContext;
import com.chatbot.core.penny.service.PennyBotManager;
import com.chatbot.core.penny.model.PennyBot;
import com.chatbot.core.penny.model.PennyBotType;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import com.chatbot.shared.dto.ApiResponse;

/**
 * Penny Bot Selection Controller - API for selecting bots in connections
 * All exceptions bubble up to GlobalExceptionHandler for standardized ErrorResponse output.
 */
@RestController
@RequestMapping("/api/penny/bots-selection")
@Slf4j
public class PennyBotSelectionController {
    
    private final PennyBotManager pennyBotManager;
    
    public PennyBotSelectionController(PennyBotManager pennyBotManager) {
        this.pennyBotManager = pennyBotManager;
    }
    
    private Long getValidatedTenantId() {
        Long tenantId = TenantContext.getTenantId();
        if (tenantId == null) {
            throw new IllegalStateException("Tenant context not found. Please provide X-Tenant-Key header");
        }
        return tenantId;
    }

    /**
     * Get available bots for current tenant (for connection selection)
     */
    @GetMapping("/available")
    public ResponseEntity<ApiResponse<List<Map<String, Object>>>> getAvailableBots(Principal principal) {
        Long tenantId = getValidatedTenantId();
        String ownerId = principal.getName();
        log.info("📋 Getting available Penny bots for owner: {} in tenant: {}", ownerId, tenantId);
        
        List<PennyBot> bots = pennyBotManager.getBotsForCurrentTenant();
        
        List<Map<String, Object>> response = bots.stream()
            .map(bot -> {
                Map<String, Object> botMap = new java.util.HashMap<>();
                botMap.put("botId", bot.getId().toString());
                botMap.put("botName", bot.getBotName());
                botMap.put("botType", bot.getBotType().name());
                botMap.put("botTypeDisplay", bot.getBotType().getDisplayName());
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
     * Get bot types available for creation
     */
    @GetMapping("/bot-types")
    public ResponseEntity<ApiResponse<List<Map<String, Object>>>> getBotTypes() {
        List<Map<String, Object>> botTypes = java.util.Arrays.stream(PennyBotType.values())
            .map(type -> {
                Map<String, Object> typeMap = new java.util.HashMap<>();
                typeMap.put("type", type.name());
                typeMap.put("displayName", type.getDisplayName());
                typeMap.put("pennyBotId", type.getPennyBotId());
                return typeMap;
            })
            .collect(Collectors.toList());
        
        return ResponseEntity.ok(ApiResponse.success(botTypes));
    }
    
    /**
     * Check if tenant can create bot of specific type
     */
    @GetMapping("/can-create/{botType}")
    public ResponseEntity<ApiResponse<Map<String, Object>>> canCreateBotType(@PathVariable String botType) {
        Long tenantId = getValidatedTenantId();
        PennyBotType type = PennyBotType.fromString(botType);
        
        List<PennyBot> existingBots = pennyBotManager.getBotsForCurrentTenant();
        boolean hasType = existingBots.stream()
            .anyMatch(bot -> bot.getBotType() == type);
        
        return ResponseEntity.ok(ApiResponse.success(Map.of(
            "canCreate", !hasType,
            "botType", type.name(),
            "displayName", type.getDisplayName(),
            "message", hasType ? 
                "Tenant already has " + type.getDisplayName() + " bot" : 
                "Can create " + type.getDisplayName() + " bot"
        )));
    }
}
