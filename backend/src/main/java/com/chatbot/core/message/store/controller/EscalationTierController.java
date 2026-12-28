package com.chatbot.core.message.store.controller;

import com.chatbot.core.message.store.model.EscalationTier;
import com.chatbot.core.message.store.repository.EscalationTierRepository;
import com.chatbot.core.message.store.service.EscalationService;
import com.chatbot.core.kernel.tenant.TenantContext;
import com.chatbot.core.kernel.tenant.TenantPermissionValidator;
import com.chatbot.core.kernel.tenant.exception.InsufficientPermissionException;
import com.chatbot.shared.exceptions.ErrorCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import com.chatbot.core.message.store.dto.EscalationTierResponse;
import jakarta.validation.Valid;
import com.chatbot.shared.dto.ApiResponse;

/**
 * REST Controller for Escalation Tier management
 * Implements Phase 2.2: Multi-tier Escalation
 */
@RestController
@RequestMapping("/api/escalation-tiers")
@RequiredArgsConstructor
@Slf4j
public class EscalationTierController {

    private final EscalationTierRepository escalationTierRepository;
    private final EscalationService escalationService;
    private final TenantPermissionValidator permissionValidator;
    private final com.chatbot.core.message.store.mapper.EscalationTierMapper escalationTierMapper;

    private void requireOwnerOrEditor() {
        Long tenantId = TenantContext.getTenantId();
        String email = permissionValidator.getCurrentUserEmail();
        if (tenantId == null || email == null || !permissionValidator.isOwnerOrEditor(tenantId, email)) {
            throw new InsufficientPermissionException(ErrorCode.INSUFFICIENT_PERMISSION,
                    "Only tenant owner or editor can modify escalation configuration");
        }
    }

    /**
     * Get all escalation tiers for current tenant
     */
    @GetMapping
    public ResponseEntity<ApiResponse<List<EscalationTierResponse>>> getEscalationTiers() {
        Long tenantId = TenantContext.getTenantId();
        if (tenantId == null) {
            return ResponseEntity.badRequest().build();
        }
        
        List<EscalationTier> tiers = escalationTierRepository.findByTenantId(tenantId);
        return ResponseEntity.ok(ApiResponse.success(tiers.stream().map(escalationTierMapper::toResponse).toList()));
    }

    /**
     * Get escalation tier by level
     */
    @GetMapping("/level/{level}")
    public ResponseEntity<ApiResponse<EscalationTierResponse>> getEscalationTierByLevel(@PathVariable Integer level) {
        Long tenantId = TenantContext.getTenantId();
        if (tenantId == null) {
            return ResponseEntity.badRequest().build();
        }
        
        EscalationTier tier = escalationTierRepository.findByTenantIdAndLevel(tenantId, level);
        if (tier == null) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok(ApiResponse.success(escalationTierMapper.toResponse(tier)));
    }

    /**
     * Create a new escalation tier
     */
    @PostMapping
    public ResponseEntity<ApiResponse<EscalationTierResponse>> createEscalationTier(@Valid @RequestBody com.chatbot.core.message.store.dto.EscalationTierRequest request) {
        requireOwnerOrEditor();
        Long tenantId = TenantContext.getTenantId();
        if (tenantId == null) {
            return ResponseEntity.badRequest().build();
        }
        
        EscalationTier tier = new EscalationTier();
        tier.setLevel(request.level());
        tier.setName(request.name());
        tier.setTimeoutSeconds(request.timeoutSeconds());
        tier.setActive(request.active());
        tier.setDescription(request.description());
        tier.setRequiredRole(request.requiredRole());
        tier.setTenantId(tenantId);
        EscalationTier createdTier = escalationTierRepository.save(tier);
        return ResponseEntity.ok(ApiResponse.success(escalationTierMapper.toResponse(createdTier)));
    }

    /**
     * Update an existing escalation tier
     */
    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<EscalationTierResponse>> updateEscalationTier(
            @PathVariable Long id,
            @Valid @RequestBody com.chatbot.core.message.store.dto.EscalationTierRequest request) {
        requireOwnerOrEditor();
        Long tenantId = TenantContext.getTenantId();
        if (tenantId == null) {
            return ResponseEntity.badRequest().build();
        }
        
        EscalationTier tier = new EscalationTier();
        tier.setLevel(request.level());
        tier.setName(request.name());
        tier.setTimeoutSeconds(request.timeoutSeconds());
        tier.setActive(request.active());
        tier.setDescription(request.description());
        tier.setRequiredRole(request.requiredRole());
        EscalationTier updatedTier = escalationService.updateEscalationTier(id, tier);
        return ResponseEntity.ok(ApiResponse.success(escalationTierMapper.toResponse(updatedTier)));
    }

    /**
     * Delete an escalation tier
     */
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteEscalationTier(@PathVariable Long id) {
        requireOwnerOrEditor();
        escalationService.deleteEscalationTier(id);
        return ResponseEntity.noContent().build();
    }

    /**
     * Create default escalation tiers for current tenant
     */
    @PostMapping("/defaults")
    public ResponseEntity<Void> createDefaultEscalationTiers() {
        requireOwnerOrEditor();
        Long tenantId = TenantContext.getTenantId();
        if (tenantId == null) {
            return ResponseEntity.badRequest().build();
        }
        
        escalationService.createDefaultEscalationTiers(tenantId);
        return ResponseEntity.noContent().build();
    }
}
