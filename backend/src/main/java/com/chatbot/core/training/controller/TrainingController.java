package com.chatbot.core.training.controller;

import com.chatbot.core.training.dto.AgentTrainingSummary;
import com.chatbot.core.training.dto.TrainingDashboardStats;
import com.chatbot.core.training.model.*;
import com.chatbot.core.training.service.*;
import com.chatbot.core.training.repository.AgentTrainingProgressRepository;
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
import com.chatbot.core.training.dto.TrainingCategoryResponse;
import com.chatbot.core.training.dto.TrainingMaterialResponse;
import com.chatbot.core.training.dto.AgentSkillResponse;
import com.chatbot.core.training.dto.AgentTrainingProgressResponse;
import com.chatbot.core.training.dto.CertificationLevelResponse;
import com.chatbot.core.training.dto.AgentCertificationResponse;
import com.chatbot.core.training.dto.AgentOnboardingTaskResponse;
import com.chatbot.core.training.dto.AgentOnboardingProgressResponse;
import com.chatbot.core.training.dto.TrainingMaterialRequest;
import com.chatbot.core.training.dto.TrainingCategoryRequest;
import com.chatbot.core.training.dto.AgentTrainingProgressRequest;
import com.chatbot.core.training.dto.AgentSkillRequest;
import com.chatbot.core.training.repository.AgentSkillRepository;
import jakarta.validation.Valid;
import com.chatbot.shared.dto.ApiResponse;

@RestController
@RequestMapping("/api/training")
@RequiredArgsConstructor
public class TrainingController {

    private final TrainingService trainingService;
    private final SkillAssessmentService skillAssessmentService;
    private final CertificationService certificationService;
    private final OnboardingService onboardingService;
    private final TenantPermissionValidator permissionValidator;
    private final AgentTrainingProgressRepository trainingProgressRepository;
    private final AgentRepository agentRepository;
    private final AgentSkillRepository agentSkillRepository;
    private final com.chatbot.core.training.mapper.TrainingMapper trainingMapper;

    private void requireOwnerOrEditor() {
        Long tenantId = TenantContext.getTenantId();
        String email = permissionValidator.getCurrentUserEmail();
        if (tenantId == null || email == null || !permissionValidator.isOwnerOrEditor(tenantId, email)) {
            throw new InsufficientPermissionException(ErrorCode.INSUFFICIENT_PERMISSION,
                    "Only tenant owner or editor can modify training configuration");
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
        Long tenantId = tenantId();
        String email = permissionValidator.getCurrentUserEmail();
        if (email == null || !permissionValidator.isActiveMember(tenantId, email)) {
            throw new InsufficientPermissionException(ErrorCode.CANNOT_ACCESS_TENANT,
                    "You are not an active member of this tenant");
        }
        return tenantId;
    }

    private Long tenantId() {
        Long tenantId = TenantContext.getTenantId();
        if (tenantId == null) {
            throw new IllegalStateException("Tenant context not set");
        }
        return tenantId;
    }

    // Training Materials
    @GetMapping("/materials")
    public ResponseEntity<ApiResponse<List<TrainingMaterialResponse>>> getAllMaterials(
            @RequestParam(required = false) Long tenantId,
            @RequestParam(required = false) Long categoryId) {
        requireActiveMember();
        if (categoryId != null) {
            return ResponseEntity.ok(ApiResponse.success(trainingService.getMaterialsByCategory(categoryId).stream().map(trainingMapper::toResponse).toList()));
        }
        return ResponseEntity.ok(ApiResponse.success(trainingService.getAllMaterials().stream().map(trainingMapper::toResponse).toList()));
    }

    @GetMapping("/materials/{id}")
    public ResponseEntity<ApiResponse<TrainingMaterialResponse>> getMaterialById(@PathVariable Long id) {
        requireActiveMember();
        return trainingService.getMaterialById(id)
                .map(m -> ResponseEntity.ok(ApiResponse.success(trainingMapper.toResponse(m))))
                .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping("/materials")
    public ResponseEntity<ApiResponse<TrainingMaterialResponse>> createTrainingMaterial(@Valid @RequestBody TrainingMaterialRequest request) {
        requireOwnerOrEditor();
        TrainingMaterial created = trainingService.createTrainingMaterial(toEntity(request));
        return ResponseEntity.ok(ApiResponse.success(trainingMapper.toResponse(created)));
    }

    @PutMapping("/materials/{id}")
    public ResponseEntity<ApiResponse<TrainingMaterialResponse>> updateMaterial(@PathVariable Long id, @Valid @RequestBody TrainingMaterialRequest request) {
        requireOwnerOrEditor();
        TrainingMaterial existing = trainingService.getMaterialById(id)
            .orElseThrow(() -> new IllegalArgumentException("Training material not found"));
        applyTo(existing, request);
        TrainingMaterial updated = trainingService.createTrainingMaterial(existing);
        return ResponseEntity.ok(ApiResponse.success(trainingMapper.toResponse(updated)));
    }

    private TrainingMaterial toEntity(TrainingMaterialRequest r) {
        TrainingMaterial m = new TrainingMaterial();
        applyTo(m, r);
        return m;
    }

    private void applyTo(TrainingMaterial m, TrainingMaterialRequest r) {
        m.setTitle(r.title());
        m.setDescription(r.description());
        m.setContent(r.content());
        m.setType(r.type());
        m.setCategoryId(r.categoryId());
        m.setStatus(r.status());
        m.setEstimatedDurationMinutes(r.estimatedDurationMinutes());
        m.setRequiredSkills(r.requiredSkills());
        m.setDifficultyLevel(r.difficultyLevel());
        m.setIsMandatory(r.isMandatory());
        m.setSequenceOrder(r.sequenceOrder());
        m.setPassScoreThreshold(r.passScoreThreshold());
        m.setQuizQuestions(r.quizQuestions());
        m.setExternalUrl(TrainingUrlValidator.validateOptionalUrl(r.externalUrl(), "externalUrl"));
        m.setFileUrl(TrainingUrlValidator.validateOptionalUrl(r.fileUrl(), "fileUrl"));
    }

    @DeleteMapping("/materials/{id}")
    public ResponseEntity<Void> deleteMaterial(@PathVariable Long id) {
        requireOwnerOrEditor();
        trainingService.deleteMaterial(id);
        return ResponseEntity.ok().build();
    }

    // Training Categories
    @GetMapping("/categories")
    public ResponseEntity<ApiResponse<List<TrainingCategoryResponse>>> getAllCategories() {
        requireActiveMember();
        return ResponseEntity.ok(ApiResponse.success(trainingService.getAllCategories().stream().map(trainingMapper::toResponse).toList()));
    }

    @GetMapping("/categories/{id}")
    public ResponseEntity<ApiResponse<TrainingCategoryResponse>> getCategoryById(@PathVariable Long id) {
        requireActiveMember();
        return trainingService.getCategoryById(id)
                .map(c -> ResponseEntity.ok(ApiResponse.success(trainingMapper.toResponse(c))))
                .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping("/categories")
    public ResponseEntity<ApiResponse<TrainingCategoryResponse>> createCategory(@Valid @RequestBody TrainingCategoryRequest request) {
        requireOwnerOrEditor();
        TrainingCategory created = trainingService.createCategory(toEntity(request));
        return ResponseEntity.ok(ApiResponse.success(trainingMapper.toResponse(created)));
    }

    @PutMapping("/categories/{id}")
    public ResponseEntity<ApiResponse<TrainingCategoryResponse>> updateCategory(@PathVariable Long id, @Valid @RequestBody TrainingCategoryRequest request) {
        requireOwnerOrEditor();
        TrainingCategory existing = trainingService.getCategoryById(id)
            .orElseThrow(() -> new IllegalArgumentException("Training category not found"));
        existing.setName(request.name());
        existing.setDescription(request.description());
        TrainingCategory updated = trainingService.createCategory(existing);
        return ResponseEntity.ok(ApiResponse.success(trainingMapper.toResponse(updated)));
    }

    private TrainingCategory toEntity(TrainingCategoryRequest r) {
        TrainingCategory c = new TrainingCategory();
        c.setName(r.name());
        c.setDescription(r.description());
        return c;
    }

    @DeleteMapping("/categories/{id}")
    public ResponseEntity<Void> deleteCategory(@PathVariable Long id) {
        requireOwnerOrEditor();
        trainingService.deleteCategory(id);
        return ResponseEntity.ok().build();
    }

    // Agent Training Progress
    @GetMapping("/progress/agent/{agentId}")
    public ResponseEntity<ApiResponse<List<AgentTrainingProgressResponse>>> getAgentProgress(@PathVariable Long agentId) {
        requireActiveMember();
        return ResponseEntity.ok(ApiResponse.success(skillAssessmentService.getAgentTrainingProgress(agentId).stream().map(trainingMapper::toResponse).toList()));
    }

    @GetMapping("/progress/material/{materialId}")
    public ResponseEntity<ApiResponse<List<AgentTrainingProgressResponse>>> getMaterialProgress(@PathVariable Long materialId) {
        Long tenantId = requireActiveMember();
        return ResponseEntity.ok(ApiResponse.success(trainingService.getMaterialProgress(materialId, tenantId).stream().map(trainingMapper::toResponse).toList()));
    }

    @PutMapping("/progress/{progressId}")
    public ResponseEntity<ApiResponse<AgentTrainingProgressResponse>> updateProgress(
            @PathVariable Long progressId,
            @Valid @RequestBody AgentTrainingProgressRequest request) {
        AgentTrainingProgress existing = trainingProgressRepository.findById(progressId)
                .orElseThrow(() -> new IllegalArgumentException("Training progress not found"));
        if (!tenantId().equals(existing.getTenantId())) {
            throw new InsufficientPermissionException(ErrorCode.CANNOT_ACCESS_TENANT,
                    "Training progress does not belong to current tenant");
        }
        requireSelfAgentOrOwnerOrEditor(existing.getAgentId());
        // Field whitelist: only mutable progress fields may be updated;
        // id/agentId/trainingId/tenantId always come from the persisted entity.
        if (request.quizScore() != null && (request.quizScore() < 0 || request.quizScore() > 100)) {
            throw new IllegalArgumentException("quizScore must be between 0 and 100");
        }
        existing.setStatus(request.status());
        existing.setProgress(request.progress());
        existing.setQuizScore(request.quizScore());
        existing.setStartedAt(request.startedAt());
        existing.setCompletedAt(request.completedAt());
        existing.setTimeSpentSeconds(request.timeSpentSeconds());
        existing.setNotes(request.notes());
        return ResponseEntity.ok(ApiResponse.success(trainingMapper.toResponse(skillAssessmentService.updateTrainingProgress(existing))));
    }

    // Agent Onboarding
    @GetMapping("/onboarding/tasks")
    public ResponseEntity<ApiResponse<List<AgentOnboardingTaskResponse>>> getAllOnboardingTasks() {
        return ResponseEntity.ok(ApiResponse.success(onboardingService.getAllOnboardingTasks(requireActiveMember()).stream().map(trainingMapper::toResponse).toList()));
    }

    @GetMapping("/onboarding/progress/agent/{agentId}")
    public ResponseEntity<ApiResponse<List<AgentOnboardingProgressResponse>>> getAgentOnboardingProgress(
            @PathVariable Long agentId) {
        return ResponseEntity.ok(ApiResponse.success(onboardingService.getAgentOnboardingProgress(agentId, requireActiveMember()).stream().map(trainingMapper::toResponse).toList()));
    }

    @PostMapping("/onboarding/tasks/{taskId}/start")
    public ResponseEntity<ApiResponse<AgentOnboardingProgressResponse>> startOnboardingTask(
            @PathVariable Long taskId,
            @Valid @RequestBody StartTaskRequest request) {
        requireSelfAgentOrOwnerOrEditor(request.agentId);
        return ResponseEntity.ok(ApiResponse.success(trainingMapper.toResponse(onboardingService.startTask(request.agentId, taskId, tenantId()))));
    }

    // Agent Skills
    @GetMapping("/skills/agent/{agentId}")
    public ResponseEntity<ApiResponse<List<AgentSkillResponse>>> getAgentSkills(@PathVariable Long agentId) {
        requireActiveMember();
        return ResponseEntity.ok(ApiResponse.success(skillAssessmentService.getAgentSkills(agentId).stream().map(trainingMapper::toResponse).toList()));
    }

    @PutMapping("/skills/{skillId}")
    public ResponseEntity<ApiResponse<AgentSkillResponse>> updateAgentSkill(
            @PathVariable Long skillId,
            @Valid @RequestBody AgentSkillRequest request) {
        requireOwnerOrEditor();
        AgentSkill existing = agentSkillRepository.findById(skillId)
                .orElseThrow(() -> new IllegalArgumentException("Agent skill not found"));
        if (!tenantId().equals(existing.getTenantId())) {
            throw new InsufficientPermissionException(ErrorCode.CANNOT_ACCESS_TENANT,
                    "Agent skill does not belong to current tenant");
        }
        // Field whitelist: agentId/tenantId/id always come from the persisted entity.
        existing.setSkillCategory(request.skillCategory());
        existing.setScore(request.score());
        existing.setProficiencyLevel(request.proficiencyLevel());
        existing.setLastAssessedAt(request.lastAssessedAt());
        existing.setAssessmentMethod(request.assessmentMethod());
        existing.setTrainingId(request.trainingId());
        existing.setPreviousScore(request.previousScore());
        existing.setAssessmentCount(request.assessmentCount());
        existing.setNotes(request.notes());
        return ResponseEntity.ok(ApiResponse.success(trainingMapper.toResponse(skillAssessmentService.updateAgentSkill(existing))));
    }

    // Certifications
    @GetMapping("/certifications/levels")
    public ResponseEntity<ApiResponse<List<CertificationLevelResponse>>> getAllCertificationLevels() {
        return ResponseEntity.ok(ApiResponse.success(certificationService.getAllCertificationLevels(requireActiveMember()).stream().map(trainingMapper::toResponse).toList()));
    }

    @GetMapping("/certifications/agent/{agentId}")
    public ResponseEntity<ApiResponse<List<AgentCertificationResponse>>> getAgentCertifications(
            @PathVariable Long agentId) {
        return ResponseEntity.ok(ApiResponse.success(certificationService.getAgentCertifications(agentId, requireActiveMember()).stream().map(trainingMapper::toResponse).toList()));
    }

    @PostMapping("/certifications/award")
    public ResponseEntity<ApiResponse<AgentCertificationResponse>> awardCertification(
            @Valid @RequestBody AwardCertificationRequest request) {
        requireOwnerOrEditor();
        Long currentTenantId = tenantId();
        agentRepository.findByIdAndTenantId(request.agentId, currentTenantId)
                .orElseThrow(() -> new IllegalArgumentException("Agent not found for tenant"));
        // Always derive issuer from the authenticated user instead of trusting client input.
        String authenticatedIssuer = permissionValidator.getCurrentUserEmail();
        return ResponseEntity.ok(ApiResponse.success(trainingMapper.toResponse(certificationService.awardCertification(
                request.agentId,
                request.certificationLevelId,
                authenticatedIssuer,
                currentTenantId
        ))));
    }

    // Training Dashboard Statistics
    @GetMapping("/dashboard/stats")
    public ResponseEntity<ApiResponse<TrainingDashboardStats>> getTrainingDashboardStats() {
        return ResponseEntity.ok(ApiResponse.success(trainingService.getTrainingDashboardStats(requireActiveMember())));
    }

    @GetMapping("/dashboard/agents")
    public ResponseEntity<ApiResponse<List<AgentTrainingSummary>>> getAgentsWithTrainingStats() {
        return ResponseEntity.ok(ApiResponse.success(trainingService.getAgentsWithTrainingStats(requireActiveMember())));
    }

    // DTOs
    public static class StartTaskRequest {
        public Long agentId;
    }

    public static class AwardCertificationRequest {
        public Long agentId;
        public Long certificationLevelId;
        public String issuedBy;
    }
}
