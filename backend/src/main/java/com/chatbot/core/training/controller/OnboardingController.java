package com.chatbot.core.training.controller;

import com.chatbot.core.training.model.AgentOnboardingProgress;
import com.chatbot.core.training.model.AgentOnboardingTask;
import com.chatbot.core.training.service.OnboardingService;
import com.chatbot.core.message.store.model.Agent;
import com.chatbot.core.message.store.repository.AgentRepository;
import com.chatbot.core.user.model.User;
import com.chatbot.core.kernel.tenant.TenantContext;
import com.chatbot.core.kernel.tenant.TenantPermissionValidator;
import com.chatbot.core.kernel.tenant.exception.InsufficientPermissionException;
import com.chatbot.shared.exceptions.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import com.chatbot.core.training.dto.AgentOnboardingTaskResponse;
import com.chatbot.core.training.dto.AgentOnboardingProgressResponse;
import com.chatbot.core.training.dto.AgentOnboardingTaskRequest;
import jakarta.validation.Valid;
import com.chatbot.shared.dto.ApiResponse;

@RestController
@RequestMapping("/api/onboarding")
@RequiredArgsConstructor
public class OnboardingController {

    private final OnboardingService onboardingService;
    private final TenantPermissionValidator permissionValidator;
    private final AgentRepository agentRepository;
    private final com.chatbot.core.training.mapper.TrainingMapper trainingMapper;

    private void requireOwnerOrEditor() {
        Long tenantId = TenantContext.getTenantId();
        String email = permissionValidator.getCurrentUserEmail();
        if (tenantId == null || email == null || !permissionValidator.isOwnerOrEditor(tenantId, email)) {
            throw new InsufficientPermissionException(ErrorCode.INSUFFICIENT_PERMISSION,
                    "Only tenant owner or editor can modify onboarding tasks");
        }
    }

    private void requireSelfAgentOrOwnerOrEditor(Long agentId) {
        Long tenantId = TenantContext.getTenantId();
        if (tenantId == null) {
            throw new IllegalStateException("Tenant context not set");
        }
        Agent agent = agentRepository.findByIdAndTenantId(agentId, tenantId)
                .orElseThrow(() -> new IllegalArgumentException("Agent not found"));
        User current = permissionValidator.getCurrentUser();
        boolean isSelf = current != null && (
                (agent.getUserId() != null && agent.getUserId().equals(current.getId()))
                || (agent.getEmail() != null && current.getEmail() != null
                    && agent.getEmail().equalsIgnoreCase(current.getEmail())));
        if (!isSelf) {
            requireOwnerOrEditor();
        }
    }

    private Long requireActiveMember() {
        Long tenantId = TenantContext.getTenantId();
        String email = permissionValidator.getCurrentUserEmail();
        if (tenantId == null || email == null || !permissionValidator.isActiveMember(tenantId, email)) {
            throw new InsufficientPermissionException(ErrorCode.CANNOT_ACCESS_TENANT,
                    "You are not an active member of this tenant");
        }
        return tenantId;
    }

    @GetMapping("/tasks")
    public ResponseEntity<ApiResponse<List<AgentOnboardingTaskResponse>>> getAllOnboardingTasks() {
        Long tenantId = requireActiveMember();
        List<AgentOnboardingTask> tasks = onboardingService.getAllOnboardingTasks(tenantId);
        return ResponseEntity.ok(ApiResponse.success(tasks.stream().map(trainingMapper::toResponse).toList()));
    }

    @PostMapping("/tasks")
    public ResponseEntity<ApiResponse<AgentOnboardingTaskResponse>> createOnboardingTask(@Valid @RequestBody AgentOnboardingTaskRequest request) {
        requireOwnerOrEditor();
        AgentOnboardingTask task = new AgentOnboardingTask();
        task.setTitle(request.title());
        task.setDescription(request.description());
        task.setType(request.type());
        task.setTrainingId(request.trainingId());
        task.setRequired(request.required());
        task.setDisplayOrder(request.displayOrder());
        task.setStatus(request.status());
        task.setEstimatedDurationMinutes(request.estimatedDurationMinutes());
        task.setInstructions(request.instructions());
        task.setExternalUrl(TrainingUrlValidator.validateOptionalUrl(request.externalUrl(), "externalUrl"));
        AgentOnboardingTask created = onboardingService.createOnboardingTask(task);
        return ResponseEntity.ok(ApiResponse.success(trainingMapper.toResponse(created)));
    }

    @PostMapping("/progress/start")
    public ResponseEntity<ApiResponse<AgentOnboardingProgressResponse>> startTask(
            @RequestParam Long agentId,
            @RequestParam Long taskId) {
        requireSelfAgentOrOwnerOrEditor(agentId);
        Long tenantId = com.chatbot.core.kernel.tenant.TenantContext.getTenantId();
        AgentOnboardingProgress progress = onboardingService.startTask(agentId, taskId, tenantId);
        return ResponseEntity.ok(ApiResponse.success(trainingMapper.toResponse(progress)));
    }

    @PostMapping("/progress/complete")
    public ResponseEntity<ApiResponse<AgentOnboardingProgressResponse>> completeTask(
            @RequestParam Long agentId,
            @RequestParam Long taskId,
            @RequestParam(required = false) String notes) {
        requireSelfAgentOrOwnerOrEditor(agentId);
        Long tenantId = com.chatbot.core.kernel.tenant.TenantContext.getTenantId();
        AgentOnboardingProgress progress = onboardingService.completeTask(agentId, taskId, tenantId, notes);
        return ResponseEntity.ok(ApiResponse.success(trainingMapper.toResponse(progress)));
    }

    @GetMapping("/progress/agent/{agentId}")
    public ResponseEntity<ApiResponse<List<AgentOnboardingProgressResponse>>> getAgentOnboardingProgress(@PathVariable Long agentId) {
        Long tenantId = requireActiveMember();
        List<AgentOnboardingProgress> progress = onboardingService.getAgentOnboardingProgress(agentId, tenantId);
        return ResponseEntity.ok(ApiResponse.success(progress.stream().map(trainingMapper::toResponse).toList()));
    }

    @PostMapping("/progress/approve")
    public ResponseEntity<Void> approveTask(
            @RequestParam Long agentId,
            @RequestParam Long taskId,
            @RequestParam(required = false) String comments) {
        requireOwnerOrEditor();
        Long tenantId = com.chatbot.core.kernel.tenant.TenantContext.getTenantId();
        Long supervisorId = permissionValidator.getCurrentUser() != null
                ? permissionValidator.getCurrentUser().getId() : null;
        onboardingService.approveTask(agentId, taskId, supervisorId, comments, tenantId);
        return ResponseEntity.ok().build();
    }

    @PostMapping("/progress/reject")
    public ResponseEntity<Void> rejectTask(
            @RequestParam Long agentId,
            @RequestParam Long taskId,
            @RequestParam(required = false) String comments) {
        requireOwnerOrEditor();
        Long tenantId = com.chatbot.core.kernel.tenant.TenantContext.getTenantId();
        Long supervisorId = permissionValidator.getCurrentUser() != null
                ? permissionValidator.getCurrentUser().getId() : null;
        onboardingService.rejectTask(agentId, taskId, supervisorId, comments, tenantId);
        return ResponseEntity.ok().build();
    }
}
