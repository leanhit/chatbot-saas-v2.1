package com.chatbot.core.routing.controller;

import com.chatbot.core.routing.dto.*;
import com.chatbot.core.routing.model.EscalationRule;
import com.chatbot.core.routing.service.IntelligentEscalationService;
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

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'SUPERVISOR')")
    public ResponseEntity<ApiResponse<EscalationRuleResponse>> createEscalationRule(@Valid @RequestBody	CreateEscalationRuleRequest request) {
        EscalationRuleResponse created = escalationService.createEscalationRule(request);
        return ResponseEntity.ok(ApiResponse.success(created));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'SUPERVISOR', 'AGENT')")
    public ResponseEntity<ApiResponse<EscalationRuleResponse>> getEscalationRule(@PathVariable Long id) {
        EscalationRuleResponse rule = escalationService.getEscalationRuleById(id);
        return ResponseEntity.ok(ApiResponse.success(rule));
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'SUPERVISOR', 'AGENT')")
    public ResponseEntity<ApiResponse<List<EscalationRuleResponse>>> getAllEscalationRules() {
        List<EscalationRuleResponse> rules = escalationService.getAllEscalationRules();
        return ResponseEntity.ok(ApiResponse.success(rules));
    }

    @GetMapping("/trigger/{triggerType}")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'SUPERVISOR', 'AGENT')")
    public ResponseEntity<ApiResponse<List<EscalationRuleResponse>>> getEscalationRulesByTriggerType(@PathVariable EscalationRule.TriggerType triggerType) {
        List<EscalationRuleResponse> rules = escalationService.getEscalationRulesByTriggerType(triggerType);
        return ResponseEntity.ok(ApiResponse.success(rules));
    }

    @GetMapping("/action/{action}")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'SUPERVISOR', 'AGENT')")
    public ResponseEntity<ApiResponse<List<EscalationRuleResponse>>> getEscalationRulesByAction(@PathVariable EscalationRule.EscalationAction action) {
        List<EscalationRuleResponse> rules = escalationService.getEscalationRulesByAction(action);
        return ResponseEntity.ok(ApiResponse.success(rules));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'SUPERVISOR')")
    public ResponseEntity<ApiResponse<EscalationRuleResponse>> updateEscalationRule(
            @PathVariable Long id,
            @Valid @RequestBody UpdateEscalationRuleRequest request) {
        EscalationRuleResponse updated = escalationService.updateEscalationRule(id, request);
        return ResponseEntity.ok(ApiResponse.success(updated));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<Void> deleteEscalationRule(@PathVariable Long id) {
        escalationService.deleteEscalationRule(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/evaluate/{conversationId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'SUPERVISOR', 'AGENT')")
    public ResponseEntity<ApiResponse<EscalationResult>> evaluateEscalation(
            @PathVariable Long conversationId,
            @RequestBody EscalationContext context) {
        EscalationResult result = escalationService.evaluateEscalation(conversationId, context);
        return ResponseEntity.ok(ApiResponse.success(result));
    }

    @GetMapping("/history/{conversationId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'SUPERVISOR', 'AGENT')")
    public ResponseEntity<ApiResponse<List<EscalationResult>>> getEscalationHistory(@PathVariable Long conversationId) {
        List<EscalationResult> history = escalationService.getEscalationHistory(conversationId);
        return ResponseEntity.ok(ApiResponse.success(history));
    }
}
