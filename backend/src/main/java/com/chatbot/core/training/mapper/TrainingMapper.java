package com.chatbot.core.training.mapper;

import com.chatbot.core.training.dto.*;
import com.chatbot.core.training.model.*;
import com.chatbot.core.message.store.model.Agent;
import org.springframework.stereotype.Component;

/**
 * Mapping training entities → response DTOs.
 */
@Component
public class TrainingMapper {

    public TrainingDashboardStats toDashboardStats(
            long totalAgents,
            long activeTraining,
            long completedTraining,
            long certifiedAgents
    ) {
        return TrainingDashboardStats.builder()
                .totalAgents(totalAgents)
                .activeTraining(activeTraining)
                .completedTraining(completedTraining)
                .certifiedAgents(certifiedAgents)
                .build();
    }

    public AgentTrainingSummary toAgentTrainingSummary(
            Agent agent,
            int onboardingProgress,
            int trainingProgress,
            int averageScore,
            String certification,
            String trainingStatus
    ) {
        return AgentTrainingSummary.builder()
                .agentId(agent.getId())
                .agentName(agent.getName())
                .agentEmail(agent.getEmail())
                .onboardingProgress(onboardingProgress)
                .trainingProgress(trainingProgress)
                .averageScore(averageScore)
                .certification(certification)
                .trainingStatus(trainingStatus)
                .build();
    }

    public AgentCertificationResponse toResponse(AgentCertification c) {
        if (c == null) return null;
        return AgentCertificationResponse.builder()
                .id(c.getId()).agentId(c.getAgentId()).certificationLevelId(c.getCertificationLevelId())
                .status(c.getStatus() != null ? c.getStatus().name() : null)
                .issuedAt(c.getIssuedAt()).expiresAt(c.getExpiresAt())
                .certificateNumber(c.getCertificateNumber()).issuedBy(c.getIssuedBy())
                .revokedAt(c.getRevokedAt()).revocationReason(c.getRevocationReason())
                .revokedBy(c.getRevokedBy()).notes(c.getNotes())
                .build();
    }

    public AgentOnboardingProgressResponse toResponse(AgentOnboardingProgress p) {
        if (p == null) return null;
        return AgentOnboardingProgressResponse.builder()
                .id(p.getId()).agentId(p.getAgentId()).taskId(p.getTaskId())
                .status(p.getStatus() != null ? p.getStatus().name() : null)
                .startedAt(p.getStartedAt()).completedAt(p.getCompletedAt())
                .timeSpentSeconds(p.getTimeSpentSeconds()).notes(p.getNotes())
                .supervisorApproval(p.getSupervisorApproval() != null ? p.getSupervisorApproval().name() : null)
                .supervisorId(p.getSupervisorId()).supervisorComments(p.getSupervisorComments())
                .approvedAt(p.getApprovedAt())
                .build();
    }

    public AgentOnboardingTaskResponse toResponse(AgentOnboardingTask t) {
        if (t == null) return null;
        return AgentOnboardingTaskResponse.builder()
                .id(t.getId()).title(t.getTitle()).description(t.getDescription())
                .type(t.getType() != null ? t.getType().name() : null)
                .trainingId(t.getTrainingId()).required(t.getRequired())
                .displayOrder(t.getDisplayOrder())
                .status(t.getStatus() != null ? t.getStatus().name() : null)
                .estimatedDurationMinutes(t.getEstimatedDurationMinutes())
                .instructions(t.getInstructions()).externalUrl(t.getExternalUrl())
                .build();
    }

    public AgentSkillResponse toResponse(AgentSkill s) {
        if (s == null) return null;
        return AgentSkillResponse.builder()
                .id(s.getId()).agentId(s.getAgentId())
                .skillCategory(s.getSkillCategory() != null ? s.getSkillCategory().name() : null)
                .score(s.getScore())
                .proficiencyLevel(s.getProficiencyLevel() != null ? s.getProficiencyLevel().name() : null)
                .lastAssessedAt(s.getLastAssessedAt())
                .assessmentMethod(s.getAssessmentMethod() != null ? s.getAssessmentMethod().name() : null)
                .trainingId(s.getTrainingId()).previousScore(s.getPreviousScore())
                .assessmentCount(s.getAssessmentCount()).notes(s.getNotes())
                .build();
    }

    public AgentTrainingProgressResponse toResponse(AgentTrainingProgress p) {
        if (p == null) return null;
        return AgentTrainingProgressResponse.builder()
                .id(p.getId()).agentId(p.getAgentId()).trainingId(p.getTrainingId())
                .status(p.getStatus() != null ? p.getStatus().name() : null)
                .progress(p.getProgress()).quizScore(p.getQuizScore())
                .startedAt(p.getStartedAt()).completedAt(p.getCompletedAt())
                .timeSpentSeconds(p.getTimeSpentSeconds()).notes(p.getNotes())
                .build();
    }

    public CertificationLevelResponse toResponse(CertificationLevel l) {
        if (l == null) return null;
        return CertificationLevelResponse.builder()
                .id(l.getId()).levelName(l.getLevelName()).description(l.getDescription())
                .requiredTrainingIds(l.getRequiredTrainingIds())
                .requiredSkillScores(l.getRequiredSkillScores())
                .requiredStats(l.getRequiredStats())
                .badgeIcon(l.getBadgeIcon()).badgeColor(l.getBadgeColor())
                .displayOrder(l.getDisplayOrder()).active(l.getActive())
                .validityDays(l.getValidityDays())
                .build();
    }

    public TrainingCategoryResponse toResponse(TrainingCategory c) {
        if (c == null) return null;
        return TrainingCategoryResponse.builder()
                .id(c.getId()).name(c.getName()).description(c.getDescription()).build();
    }

    public TrainingMaterialResponse toResponse(TrainingMaterial m) {
        if (m == null) return null;
        return TrainingMaterialResponse.builder()
                .id(m.getId()).title(m.getTitle()).description(m.getDescription())
                .content(m.getContent())
                .type(m.getType() != null ? m.getType().name() : null)
                .categoryId(m.getCategoryId())
                .status(m.getStatus() != null ? m.getStatus().name() : null)
                .estimatedDurationMinutes(m.getEstimatedDurationMinutes())
                .requiredSkills(m.getRequiredSkills())
                .difficultyLevel(m.getDifficultyLevel() != null ? m.getDifficultyLevel().name() : null)
                .isMandatory(m.getIsMandatory())
                .sequenceOrder(m.getSequenceOrder())
                .passScoreThreshold(m.getPassScoreThreshold())
                .quizQuestions(m.getQuizQuestions())
                .externalUrl(m.getExternalUrl()).fileUrl(m.getFileUrl())
                .build();
    }
}
