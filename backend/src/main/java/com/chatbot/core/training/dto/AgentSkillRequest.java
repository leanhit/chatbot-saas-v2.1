package com.chatbot.core.training.dto;

import lombok.Builder;
import com.chatbot.core.training.model.AgentSkill;

@Builder
public record AgentSkillRequest(
        AgentSkill.SkillCategory skillCategory,
        Integer score,
        AgentSkill.ProficiencyLevel proficiencyLevel,
        String lastAssessedAt,
        AgentSkill.AssessmentMethod assessmentMethod,
        Long trainingId,
        Integer previousScore,
        Integer assessmentCount,
        String notes
) {}
