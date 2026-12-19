package com.chatbot.core.training.dto;

import lombok.Builder;
import com.chatbot.core.training.model.AgentSkill;

@Builder
public record AgentSkillResponse(
        Long id,
        Long agentId,
        String skillCategory,
        Integer score,
        String proficiencyLevel,
        String lastAssessedAt,
        String assessmentMethod,
        Long trainingId,
        Integer previousScore,
        Integer assessmentCount,
        String notes
) {}
