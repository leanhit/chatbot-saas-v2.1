package com.chatbot.core.training.dto;

import lombok.Builder;
import com.chatbot.core.training.model.CertificationLevel;

@Builder
public record CertificationLevelResponse(
        Long id,
        String levelName,
        String description,
        String requiredTrainingIds,
        String requiredSkillScores,
        String requiredStats,
        String badgeIcon,
        String badgeColor,
        Integer displayOrder,
        Boolean active,
        Integer validityDays
) {}
