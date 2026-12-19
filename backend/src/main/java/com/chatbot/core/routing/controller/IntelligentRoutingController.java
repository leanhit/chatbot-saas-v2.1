package com.chatbot.core.routing.controller;

import com.chatbot.core.routing.dto.*;
import com.chatbot.core.routing.model.RoutingRule;
import com.chatbot.core.routing.service.IntelligentRoutingService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import com.chatbot.shared.dto.ApiResponse;

@RestController
@RequestMapping("/api/routing/rules")
@RequiredArgsConstructor
@Slf4j
public class IntelligentRoutingController {

    private final IntelligentRoutingService routingService;

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'SUPERVISOR')")
    public ResponseEntity<ApiResponse<RoutingRuleConfigResponse>> createRoutingRule(@Valid @RequestBody CreateRoutingRuleRequest request) {
        RoutingRuleConfigResponse created = routingService.createRoutingRule(request);
        return ResponseEntity.ok(ApiResponse.success(created));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'SUPERVISOR', 'AGENT')")
    public ResponseEntity<ApiResponse<RoutingRuleConfigResponse>> getRoutingRule(@PathVariable Long id) {
        RoutingRuleConfigResponse rule = routingService.getRoutingRuleById(id);
        return ResponseEntity.ok(ApiResponse.success(rule));
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'SUPERVISOR', 'AGENT')")
    public ResponseEntity<ApiResponse<List<RoutingRuleConfigResponse>>> getAllRoutingRules() {
        List<RoutingRuleConfigResponse> rules = routingService.getAllRoutingRules();
        return ResponseEntity.ok(ApiResponse.success(rules));
    }

    @GetMapping("/type/{ruleType}")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'SUPERVISOR', 'AGENT')")
    public ResponseEntity<ApiResponse<List<RoutingRuleConfigResponse>>> getRoutingRulesByType(@PathVariable RoutingRule.RoutingRuleType ruleType) {
        List<RoutingRuleConfigResponse> rules = routingService.getRoutingRulesByType(ruleType);
        return ResponseEntity.ok(ApiResponse.success(rules));
    }

    @GetMapping("/target/{targetType}")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'SUPERVISOR', 'AGENT')")
    public ResponseEntity<ApiResponse<List<RoutingRuleConfigResponse>>> getRoutingRulesByTargetType(@PathVariable RoutingRule.TargetType targetType) {
        List<RoutingRuleConfigResponse> rules = routingService.getRoutingRulesByTargetType(targetType);
        return ResponseEntity.ok(ApiResponse.success(rules));
    }

    @GetMapping("/default")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'SUPERVISOR', 'AGENT')")
    public ResponseEntity<ApiResponse<RoutingRuleConfigResponse>> getDefaultRoutingRule() {
        RoutingRuleConfigResponse rule = routingService.getDefaultRoutingRule();
        return ResponseEntity.ok(ApiResponse.success(rule));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'SUPERVISOR')")
    public ResponseEntity<ApiResponse<RoutingRuleConfigResponse>> updateRoutingRule(
            @PathVariable Long id,
            @Valid @RequestBody UpdateRoutingRuleRequest request) {
        RoutingRuleConfigResponse updated = routingService.updateRoutingRule(id, request);
        return ResponseEntity.ok(ApiResponse.success(updated));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<Void> deleteRoutingRule(@PathVariable Long id) {
        routingService.deleteRoutingRule(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/route/{conversationId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'SUPERVISOR', 'AGENT')")
    public ResponseEntity<ApiResponse<RoutingAssignmentResult>> routeConversation(
            @PathVariable Long conversationId,
            @RequestBody Map<String, Object> conversationContext) {
        RoutingAssignmentResult result = routingService.routeConversation(conversationId, conversationContext);
        return ResponseEntity.ok(ApiResponse.success(result));
    }

    @GetMapping("/history/{conversationId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'SUPERVISOR', 'AGENT')")
    public ResponseEntity<ApiResponse<List<RoutingAssignmentResult>>> getRoutingHistory(@PathVariable Long conversationId) {
        List<RoutingAssignmentResult> history = routingService.getRoutingHistory(conversationId);
        return ResponseEntity.ok(ApiResponse.success(history));
    }
}
