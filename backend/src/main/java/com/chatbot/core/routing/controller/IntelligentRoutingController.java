package com.chatbot.core.routing.controller;

import com.chatbot.core.routing.dto.*;
import com.chatbot.core.routing.model.RoutingRule;
import com.chatbot.core.routing.service.IntelligentRoutingService;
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
import java.util.Map;
import com.chatbot.shared.dto.ApiResponse;

@RestController
@RequestMapping("/api/routing/rules")
@RequiredArgsConstructor
@Slf4j
public class IntelligentRoutingController {

    private final IntelligentRoutingService routingService;
    private final TenantPermissionValidator permissionValidator;

    private void requireActiveMember() {
        Long tenantId = TenantContext.getTenantId();
        String email = permissionValidator.getCurrentUserEmail();
        if (tenantId == null || email == null || !permissionValidator.isActiveMember(tenantId, email)) {
            throw new InsufficientPermissionException(ErrorCode.CANNOT_ACCESS_TENANT,
                    "Only active tenant members can access routing rules");
        }
    }

    private void requireOwnerOrEditor() {
        Long tenantId = TenantContext.getTenantId();
        String email = permissionValidator.getCurrentUserEmail();
        if (tenantId == null || email == null || !permissionValidator.isOwnerOrEditor(tenantId, email)) {
            throw new InsufficientPermissionException(ErrorCode.INSUFFICIENT_PERMISSION,
                    "Only tenant owners or editors can modify routing rules");
        }
    }

    @PostMapping
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<RoutingRuleConfigResponse>> createRoutingRule(@Valid @RequestBody CreateRoutingRuleRequest request) {
        requireOwnerOrEditor();
        RoutingRuleConfigResponse created = routingService.createRoutingRule(request);
        return ResponseEntity.ok(ApiResponse.success(created));
    }

    @GetMapping("/{id}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<RoutingRuleConfigResponse>> getRoutingRule(@PathVariable Long id) {
        requireActiveMember();
        RoutingRuleConfigResponse rule = routingService.getRoutingRuleById(id);
        return ResponseEntity.ok(ApiResponse.success(rule));
    }

    @GetMapping
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<RoutingRuleConfigResponse>>> getAllRoutingRules() {
        requireActiveMember();
        List<RoutingRuleConfigResponse> rules = routingService.getAllRoutingRules();
        return ResponseEntity.ok(ApiResponse.success(rules));
    }

    @GetMapping("/type/{ruleType}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<RoutingRuleConfigResponse>>> getRoutingRulesByType(@PathVariable RoutingRule.RoutingRuleType ruleType) {
        requireActiveMember();
        List<RoutingRuleConfigResponse> rules = routingService.getRoutingRulesByType(ruleType);
        return ResponseEntity.ok(ApiResponse.success(rules));
    }

    @GetMapping("/target/{targetType}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<RoutingRuleConfigResponse>>> getRoutingRulesByTargetType(@PathVariable RoutingRule.TargetType targetType) {
        requireActiveMember();
        List<RoutingRuleConfigResponse> rules = routingService.getRoutingRulesByTargetType(targetType);
        return ResponseEntity.ok(ApiResponse.success(rules));
    }

    @GetMapping("/default")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<RoutingRuleConfigResponse>> getDefaultRoutingRule() {
        requireActiveMember();
        RoutingRuleConfigResponse rule = routingService.getDefaultRoutingRule();
        return ResponseEntity.ok(ApiResponse.success(rule));
    }

    @PutMapping("/{id}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<RoutingRuleConfigResponse>> updateRoutingRule(
            @PathVariable Long id,
            @Valid @RequestBody UpdateRoutingRuleRequest request) {
        requireOwnerOrEditor();
        RoutingRuleConfigResponse updated = routingService.updateRoutingRule(id, request);
        return ResponseEntity.ok(ApiResponse.success(updated));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<Void> deleteRoutingRule(@PathVariable Long id) {
        requireOwnerOrEditor();
        routingService.deleteRoutingRule(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/route/{conversationId}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<RoutingAssignmentResult>> routeConversation(
            @PathVariable Long conversationId,
            @RequestBody Map<String, Object> conversationContext) {
        requireActiveMember();
        RoutingAssignmentResult result = routingService.routeConversation(conversationId, conversationContext);
        return ResponseEntity.ok(ApiResponse.success(result));
    }

    @GetMapping("/history/{conversationId}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<RoutingAssignmentResult>>> getRoutingHistory(@PathVariable Long conversationId) {
        requireActiveMember();
        List<RoutingAssignmentResult> history = routingService.getRoutingHistory(conversationId);
        return ResponseEntity.ok(ApiResponse.success(history));
    }
}
