package com.chatbot.core.training.dto;

import lombok.Builder;
import jakarta.validation.constraints.NotBlank;

@Builder
public record CertificationLevelRequest(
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
