package com.chatbot.core.training.dto;

import lombok.Builder;

@Builder
public record SkillGapResponse(
        String category,
        Integer currentScore,
        Integer targetScore,
        Integer gap,
        String currentLevel
) {}
