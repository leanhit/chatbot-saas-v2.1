package com.chatbot.core.training.service;

import com.chatbot.core.message.store.model.Agent;
import com.chatbot.core.message.store.repository.AgentRepository;
import com.chatbot.core.message.store.service.AgentAssignmentService;
import com.chatbot.core.training.dto.AgentTrainingSummary;
import com.chatbot.core.training.dto.TrainingDashboardStats;
import com.chatbot.core.training.mapper.TrainingMapper;
import com.chatbot.core.training.model.AgentCertification;
import com.chatbot.core.training.model.AgentOnboardingProgress;
import com.chatbot.core.training.model.AgentSkill;
import com.chatbot.core.training.model.AgentTrainingProgress;
import com.chatbot.core.training.model.CertificationLevel;
import com.chatbot.core.training.model.TrainingCategory;
import com.chatbot.core.training.model.TrainingMaterial;
import com.chatbot.core.training.repository.AgentCertificationRepository;
import com.chatbot.core.training.repository.AgentOnboardingProgressRepository;
import com.chatbot.core.training.repository.AgentSkillRepository;
import com.chatbot.core.training.repository.AgentTrainingProgressRepository;
import com.chatbot.core.training.repository.CertificationLevelRepository;
import com.chatbot.core.training.repository.TrainingCategoryRepository;
import com.chatbot.core.training.repository.TrainingMaterialRepository;
import com.chatbot.core.tenant.service.TenantAuditLogService;
import com.chatbot.core.kernel.tenant.TenantPermissionValidator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import com.chatbot.shared.utils.DateUtils;

@Service
@RequiredArgsConstructor
@Slf4j
public class TrainingService {

    private final TrainingMaterialRepository trainingMaterialRepository;
    private final TrainingCategoryRepository trainingCategoryRepository;
    private final AgentTrainingProgressRepository trainingProgressRepository;
    private final AgentSkillRepository agentSkillRepository;
    private final AgentRepository agentRepository;
    private final AgentCertificationRepository certificationRepository;
    private final AgentOnboardingProgressRepository onboardingProgressRepository;
    private final CertificationLevelRepository certificationLevelRepository;
    private final CertificationService certificationService;
    private final AgentAssignmentService agentAssignmentService;
    private final TenantAuditLogService auditLogService;
    private final TenantPermissionValidator permissionValidator;
    private final TrainingMapper trainingMapper;

    private String currentUserEmail() {
        try {
            return permissionValidator.getCurrentUserEmail();
        } catch (Exception e) {
            return "system";
        }
    }

    // Training Materials — bounded to MAX_LIST_SIZE (P2-A)
    private static final int MAX_LIST_SIZE = 200;

    public List<TrainingMaterial> getAllMaterials() {
        Long tenantId = com.chatbot.core.kernel.tenant.TenantContext.getTenantId();
        if (tenantId == null) {
            throw new IllegalStateException("Tenant context not set");
        }
        return trainingMaterialRepository.findByTenantId(tenantId, PageRequest.of(0, MAX_LIST_SIZE));
    }

    public List<TrainingMaterial> getMaterialsByCategory(Long categoryId) {
        Long tenantId = com.chatbot.core.kernel.tenant.TenantContext.getTenantId();
        if (tenantId == null) {
            throw new IllegalStateException("Tenant context not set");
        }
        return trainingMaterialRepository.findByTenantIdAndCategoryId(tenantId, categoryId, PageRequest.of(0, MAX_LIST_SIZE));
    }

    public Optional<TrainingMaterial> getMaterialById(Long id) {
        Long tenantId = com.chatbot.core.kernel.tenant.TenantContext.getTenantId();
        if (tenantId == null) {
            throw new IllegalStateException("Tenant context not set");
        }
        return trainingMaterialRepository.findById(id)
            .filter(material -> material.getTenantId().equals(tenantId));
    }

    public TrainingMaterial createTrainingMaterial(TrainingMaterial trainingMaterial) {
        Long tenantId = com.chatbot.core.kernel.tenant.TenantContext.getTenantId();
        if (tenantId == null) {
            throw new IllegalStateException("Tenant context not set");
        }
        trainingMaterial.setTenantId(tenantId);
        TrainingMaterial saved = trainingMaterialRepository.save(trainingMaterial);
        auditLogService.logActionAsync(tenantId, currentUserEmail(),
                "TRAINING_MATERIAL_CREATED", "materialId=" + saved.getId() + ", title=" + saved.getTitle());
        return saved;
    }

    public void deleteMaterial(Long id) {
        Long tenantId = com.chatbot.core.kernel.tenant.TenantContext.getTenantId();
        if (tenantId == null) {
            throw new IllegalStateException("Tenant context not set");
        }
        TrainingMaterial material = trainingMaterialRepository.findById(id)
            .orElseThrow(() -> new IllegalArgumentException("Training material not found"));
        if (!material.getTenantId().equals(tenantId)) {
            throw new IllegalArgumentException("Training material does not belong to this tenant");
        }
        trainingMaterialRepository.deleteById(id);
        auditLogService.logActionAsync(tenantId, currentUserEmail(),
                "TRAINING_MATERIAL_DELETED", "materialId=" + id);
    }

    // Training Categories
    public List<TrainingCategory> getAllCategories() {
        Long tenantId = com.chatbot.core.kernel.tenant.TenantContext.getTenantId();
        if (tenantId == null) {
            throw new IllegalStateException("Tenant context not set");
        }
        return trainingCategoryRepository.findByTenantId(tenantId);
    }

    public Optional<TrainingCategory> getCategoryById(Long id) {
        Long tenantId = com.chatbot.core.kernel.tenant.TenantContext.getTenantId();
        if (tenantId == null) {
            throw new IllegalStateException("Tenant context not set");
        }
        return trainingCategoryRepository.findById(id)
            .filter(category -> category.getTenantId().equals(tenantId));
    }

    public TrainingCategory createCategory(TrainingCategory category) {
        Long tenantId = com.chatbot.core.kernel.tenant.TenantContext.getTenantId();
        if (tenantId == null) {
            throw new IllegalStateException("Tenant context not set");
        }
        category.setTenantId(tenantId);
        TrainingCategory saved = trainingCategoryRepository.save(category);
        auditLogService.logActionAsync(tenantId, currentUserEmail(),
                "TRAINING_CATEGORY_CREATED", "categoryId=" + saved.getId() + ", name=" + saved.getName());
        return saved;
    }

    public void deleteCategory(Long id) {
        Long tenantId = com.chatbot.core.kernel.tenant.TenantContext.getTenantId();
        if (tenantId == null) {
            throw new IllegalStateException("Tenant context not set");
        }
        TrainingCategory category = trainingCategoryRepository.findById(id)
            .orElseThrow(() -> new IllegalArgumentException("Training category not found"));
        if (!category.getTenantId().equals(tenantId)) {
            throw new IllegalArgumentException("Training category does not belong to this tenant");
        }
        trainingCategoryRepository.deleteById(id);
        auditLogService.logActionAsync(tenantId, currentUserEmail(),
                "TRAINING_CATEGORY_DELETED", "categoryId=" + id);
    }

    @Transactional("appTransactionManager")
    public AgentTrainingProgress completeTraining(Long agentId, Long trainingId, Integer quizScore, Long tenantId) {
        // Update training progress
        AgentTrainingProgress progress = trainingProgressRepository
            .findByAgentIdAndTrainingIdAndTenantId(agentId, trainingId, tenantId)
            .orElse(AgentTrainingProgress.builder()
                .agentId(agentId)
                .trainingId(trainingId)
                .build());
        progress.setTenantId(tenantId);

        progress.setStatus(AgentTrainingProgress.ProgressStatus.COMPLETED);
        progress.setProgress(100);
        progress.setQuizScore(quizScore);
        progress.setCompletedAt(com.chatbot.shared.utils.DateUtils.nowUtcLocalDateTime().toString());
        trainingProgressRepository.save(progress);

        // Update skill score based on training completion
        // (tenant-scoped lookup: material must belong to same tenant)
        TrainingMaterial training = trainingMaterialRepository.findByIdAndTenantId(trainingId, tenantId).orElse(null);
        if (training != null && training.getRequiredSkills() != null && !training.getRequiredSkills().isEmpty()) {
            // Use first skill category from required skills
            String firstSkill = training.getRequiredSkills().iterator().next();
            AgentSkill.SkillCategory skillCategory = AgentSkill.SkillCategory.valueOf(firstSkill);
            updateSkillScore(agentId, skillCategory, quizScore, tenantId);
        }

        // Phase 3: auto-award certifications if agent now meets requirements
        try {
            certificationService.checkAndAutoAwardCertifications(agentId, tenantId);
        } catch (Exception e) {
            log.warn("[Certification] Auto-award check failed for agent {}: {}", agentId, e.getMessage());
        }

        return progress;
    }

    public List<AgentTrainingProgress> getMaterialProgress(Long materialId, Long tenantId) {
        return trainingProgressRepository.findByTrainingIdAndTenantId(materialId, tenantId);
    }

    public TrainingDashboardStats getTrainingDashboardStats(Long tenantId) {
        // Get all agents for tenant
        List<com.chatbot.core.message.store.model.Agent> agents = agentRepository.findByTenantId(tenantId);
        
        long totalAgents = agents.size();
        
        // Count agents with active training
        long activeTraining = 0;
        long completedTraining = 0;
        long certifiedAgents = 0;
        
        for (com.chatbot.core.message.store.model.Agent agent : agents) {
            // Check training progress
            List<AgentTrainingProgress> progress = trainingProgressRepository.findByAgentIdAndTenantId(agent.getId(), tenantId);
            boolean hasActive = progress.stream().anyMatch(p -> p.getStatus() == AgentTrainingProgress.ProgressStatus.IN_PROGRESS);
            boolean hasCompleted = progress.stream().anyMatch(p -> p.getStatus() == AgentTrainingProgress.ProgressStatus.COMPLETED);
            
            if (hasActive) activeTraining++;
            if (hasCompleted) completedTraining++;
            
            // Check certifications
            List<AgentCertification> certifications = certificationRepository.findByAgentIdAndTenantId(agent.getId(), tenantId);
            if (!certifications.isEmpty()) {
                certifiedAgents++;
            }
        }
        
        return trainingMapper.toDashboardStats(
                totalAgents, activeTraining, completedTraining, certifiedAgents
        );
    }

    public List<AgentTrainingSummary> getAgentsWithTrainingStats(Long tenantId) {
        // Get all agents for tenant
        List<com.chatbot.core.message.store.model.Agent> agents = agentRepository.findByTenantId(tenantId);
        
        List<AgentTrainingSummary> summaries = new java.util.ArrayList<>();
        
        for (com.chatbot.core.message.store.model.Agent agent : agents) {
            Integer trainingProgressVal = 0;
            String trainingStatus = "NOT_STARTED";
            Integer onboardingProgressVal = 0;
            Integer averageScoreVal = 0;
            String certificationVal = null;
            
            // Get training progress
            List<AgentTrainingProgress> trainingProgress = trainingProgressRepository.findByAgentIdAndTenantId(agent.getId(), tenantId);
            if (!trainingProgress.isEmpty()) {
                int totalProgress = trainingProgress.stream()
                    .mapToInt(p -> p.getProgress() != null ? p.getProgress() : 0).sum();
                int avgProgress = totalProgress / trainingProgress.size();
                trainingProgressVal = avgProgress;
                
                // Determine training status
                boolean hasCompleted = trainingProgress.stream().anyMatch(p -> p.getStatus() == AgentTrainingProgress.ProgressStatus.COMPLETED);
                boolean hasInProgress = trainingProgress.stream().anyMatch(p -> p.getStatus() == AgentTrainingProgress.ProgressStatus.IN_PROGRESS);
                
                if (hasCompleted) {
                    trainingStatus = "COMPLETED";
                } else if (hasInProgress) {
                    trainingStatus = "IN_PROGRESS";
                }
            }
            
            // Get onboarding progress
            List<AgentOnboardingProgress> onboardingProgress = onboardingProgressRepository.findByAgentIdAndTenantId(agent.getId(), tenantId);
            if (!onboardingProgress.isEmpty()) {
                int completedTasks = (int) onboardingProgress.stream()
                    .filter(p -> p.getStatus() == AgentOnboardingProgress.CompletionStatus.COMPLETED)
                    .count();
                int totalTasks = onboardingProgress.size();
                onboardingProgressVal = totalTasks > 0 ? (completedTasks * 100) / totalTasks : 0;
            }
            
            // Get average skill score
            List<AgentSkill> skills = agentSkillRepository.findByAgentIdAndTenantId(agent.getId(), tenantId);
            if (!skills.isEmpty()) {
                int totalScore = skills.stream()
                    .mapToInt(s -> s.getScore() != null ? s.getScore() : 0).sum();
                averageScoreVal = totalScore / skills.size();
            }
            
            // Get certification
            List<AgentCertification> certifications = certificationRepository.findByAgentIdAndTenantId(agent.getId(), tenantId);
            if (!certifications.isEmpty()) {
                // Get the highest level certification
                AgentCertification highestCert = certifications.stream()
                    .max((c1, c2) -> {
                        CertificationLevel level1 = certificationLevelRepository.findByIdAndTenantId(c1.getCertificationLevelId(), tenantId).orElse(null);
                        CertificationLevel level2 = certificationLevelRepository.findByIdAndTenantId(c2.getCertificationLevelId(), tenantId).orElse(null);
                        if (level1 == null || level2 == null
                                || level1.getDisplayOrder() == null || level2.getDisplayOrder() == null) return 0;
                        return Integer.compare(level1.getDisplayOrder(), level2.getDisplayOrder());
                    })
                    .orElse(null);
                
                if (highestCert != null) {
                    CertificationLevel level = certificationLevelRepository.findByIdAndTenantId(highestCert.getCertificationLevelId(), tenantId).orElse(null);
                    certificationVal = level != null ? level.getLevelName() : null;
                }
            }
            
            summaries.add(trainingMapper.toAgentTrainingSummary(
                    agent,
                    onboardingProgressVal,
                    trainingProgressVal,
                    averageScoreVal,
                    certificationVal,
                    trainingStatus
            ));
        }
        
        return summaries;
    }

    private void updateSkillScore(Long agentId, AgentSkill.SkillCategory skillCategory, Integer quizScore, Long tenantId) {
        if (quizScore == null) {
            return;
        }
        int boundedQuizScore = Math.max(0, Math.min(100, quizScore));
        AgentSkill skill = agentSkillRepository
            .findByAgentIdAndSkillCategoryAndTenantId(agentId, skillCategory, tenantId)
            .orElse(AgentSkill.builder()
                .agentId(agentId)
                .skillCategory(skillCategory)
                .score(0)
                .proficiencyLevel(AgentSkill.ProficiencyLevel.BEGINNER)
                .build());
        skill.setTenantId(tenantId);

        // Update score based on quiz result
        int currentScore = skill.getScore() != null ? skill.getScore() : 0;
        int newScore = (currentScore + boundedQuizScore) / 2; // Average of current and new score
        skill.setScore(newScore);

        // Update proficiency level based on score
        if (newScore >= 80) {
            skill.setProficiencyLevel(AgentSkill.ProficiencyLevel.EXPERT);
        } else if (newScore >= 60) {
            skill.setProficiencyLevel(AgentSkill.ProficiencyLevel.INTERMEDIATE);
        } else {
            skill.setProficiencyLevel(AgentSkill.ProficiencyLevel.BEGINNER);
        }

        agentSkillRepository.save(skill);

        // Bridge to routing: expose skill on Agent.skills when INTERMEDIATE+
        if (newScore >= 60) {
            try {
                agentAssignmentService.addSkillToAgent(agentId, skillCategory.name().toLowerCase());
            } catch (Exception e) {
                log.warn("[SkillBridge] Failed to sync skill {} to agent {}: {}", skillCategory, agentId, e.getMessage());
            }
        }
    }
}
