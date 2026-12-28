package com.chatbot.core.routing.controller;

import com.chatbot.core.routing.dto.*;
import com.chatbot.core.routing.model.EscalationRule;
import com.chatbot.core.routing.service.IntelligentEscalationService;
import com.chatbot.core.kernel.tenant.exception.InsufficientPermissionException;
import com.chatbot.core.kernel.tenant.TenantContext;
import com.chatbot.core.kernel.tenant.TenantPermissionValidator;
import com.chatbot.shared.exceptions.ErrorCode;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import com.chatbot.shared.dto.ApiResponse;

@RestController
@RequestMapping("/api/routing/escalation-rules")
@RequiredArgsConstructor
@Slf4j
public class IntelligentEscalationController {

    private final IntelligentEscalationService escalationService;
    private final TenantPermissionValidator permissionValidator;

    private void requireActiveMember() {
        Long tenantId = TenantContext.getTenantId();
        String email = permissionValidator.getCurrentUserEmail();
        if (tenantId == null || email == null || !permissionValidator.isActiveMember(tenantId, email)) {
            throw new InsufficientPermissionException(ErrorCode.CANNOT_ACCESS_TENANT,
                    "Only active tenant members can access escalation rules");
        }
    }

    private void requireOwnerOrEditor() {
        Long tenantId = TenantContext.getTenantId();
        String email = permissionValidator.getCurrentUserEmail();
        if (tenantId == null || email == null || !permissionValidator.isOwnerOrEditor(tenantId, email)) {
            throw new InsufficientPermissionException(ErrorCode.INSUFFICIENT_PERMISSION,
                    "Only tenant owners or editors can modify escalation rules");
        }
    }

    @PostMapping
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<EscalationRuleResponse>> createEscalationRule(@Valid @RequestBody	CreateEscalationRuleRequest request) {
        requireOwnerOrEditor();
        EscalationRuleResponse created = escalationService.createEscalationRule(request);
        return ResponseEntity.ok(ApiResponse.success(created));
    }

    @GetMapping("/{id}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<EscalationRuleResponse>> getEscalationRule(@PathVariable Long id) {
        requireActiveMember();
        EscalationRuleResponse rule = escalationService.getEscalationRuleById(id);
        return ResponseEntity.ok(ApiResponse.success(rule));
    }

    @GetMapping
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<EscalationRuleResponse>>> getAllEscalationRules() {
        requireActiveMember();
        List<EscalationRuleResponse> rules = escalationService.getAllEscalationRules();
        return ResponseEntity.ok(ApiResponse.success(rules));
    }

    @GetMapping("/trigger/{triggerType}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<EscalationRuleResponse>>> getEscalationRulesByTriggerType(@PathVariable EscalationRule.TriggerType triggerType) {
        requireActiveMember();
        List<EscalationRuleResponse> rules = escalationService.getEscalationRulesByTriggerType(triggerType);
        return ResponseEntity.ok(ApiResponse.success(rules));
    }

    @GetMapping("/action/{action}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<EscalationRuleResponse>>> getEscalationRulesByAction(@PathVariable EscalationRule.EscalationAction action) {
        requireActiveMember();
        List<EscalationRuleResponse> rules = escalationService.getEscalationRulesByAction(action);
        return ResponseEntity.ok(ApiResponse.success(rules));
    }

    @PutMapping("/{id}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<EscalationRuleResponse>> updateEscalationRule(
            @PathVariable Long id,
            @Valid @RequestBody UpdateEscalationRuleRequest request) {
        requireOwnerOrEditor();
        EscalationRuleResponse updated = escalationService.updateEscalationRule(id, request);
        return ResponseEntity.ok(ApiResponse.success(updated));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<Void> deleteEscalationRule(@PathVariable Long id) {
        requireOwnerOrEditor();
        escalationService.deleteEscalationRule(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/evaluate/{conversationId}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<EscalationResult>> evaluateEscalation(
            @PathVariable Long conversationId,
            @RequestBody EscalationContext context) {
        requireActiveMember();
        EscalationResult result = escalationService.evaluateEscalation(conversationId, context);
        return ResponseEntity.ok(ApiResponse.success(result));
    }

    @GetMapping("/history/{conversationId}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<EscalationResult>>> getEscalationHistory(@PathVariable Long conversationId) {
        requireActiveMember();
        List<EscalationResult> history = escalationService.getEscalationHistory(conversationId);
        return ResponseEntity.ok(ApiResponse.success(history));
    }
}
