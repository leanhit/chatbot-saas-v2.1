package com.chatbot.core.routing.controller;

import com.chatbot.core.routing.dto.AgentWorkloadDto;
import com.chatbot.core.routing.dto.AssignConversationRequest;
import com.chatbot.core.routing.dto.RoutingAssignmentResult;
import com.chatbot.core.routing.service.IntelligentRoutingService;
import com.chatbot.core.kernel.tenant.TenantContext;
import com.chatbot.core.kernel.tenant.TenantPermissionValidator;
import com.chatbot.core.kernel.tenant.exception.InsufficientPermissionException;
import com.chatbot.shared.exceptions.ErrorCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import com.chatbot.shared.dto.ApiResponse;

@RestController
@RequestMapping("/api/routing")
@RequiredArgsConstructor
@Slf4j
public class AgentWorkloadController {

    private final IntelligentRoutingService routingService;
    private final TenantPermissionValidator permissionValidator;

    private void requireActiveMember() {
        Long tenantId = TenantContext.getTenantId();
        String email = permissionValidator.getCurrentUserEmail();
        if (tenantId == null || email == null || !permissionValidator.isActiveMember(tenantId, email)) {
            throw new InsufficientPermissionException(ErrorCode.CANNOT_ACCESS_TENANT,
                    "Only active tenant members can view agent workloads");
        }
    }

    private void requireOwnerOrEditor() {
        Long tenantId = TenantContext.getTenantId();
        String email = permissionValidator.getCurrentUserEmail();
        if (tenantId == null || email == null || !permissionValidator.isOwnerOrEditor(tenantId, email)) {
            throw new InsufficientPermissionException(ErrorCode.INSUFFICIENT_PERMISSION,
                    "Only tenant owner or editor can manually assign conversations");
        }
    }

    @GetMapping("/agent-workloads")
    public ResponseEntity<ApiResponse<List<AgentWorkloadDto>>> getAgentWorkloads(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String search) {
        requireActiveMember();
        List<AgentWorkloadDto> workloads = routingService.getAgentWorkloads(status, search);
        return ResponseEntity.ok(ApiResponse.success(workloads));
    }

    @GetMapping("/agent-workloads/{agentId}")
    public ResponseEntity<ApiResponse<AgentWorkloadDto>> getAgentWorkload(@PathVariable Long agentId) {
        requireActiveMember();
        AgentWorkloadDto workload = routingService.getAgentWorkloadById(agentId);
        return ResponseEntity.ok(ApiResponse.success(workload));
    }

    @PostMapping("/assign")
    public ResponseEntity<ApiResponse<RoutingAssignmentResult>> assignConversation(
            @RequestBody AssignConversationRequest request) {
        requireOwnerOrEditor();
        Long conversationId = request.conversationId();
        Long agentId = request.agentId();
        String reason = request.reason();
        
        RoutingAssignmentResult result = routingService.assignConversationToAgent(conversationId, agentId, reason);
        return ResponseEntity.ok(ApiResponse.success(result));
    }
}
