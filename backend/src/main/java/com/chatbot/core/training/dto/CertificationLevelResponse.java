package com.chatbot.core.training.dto;

import lombok.Builder;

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
