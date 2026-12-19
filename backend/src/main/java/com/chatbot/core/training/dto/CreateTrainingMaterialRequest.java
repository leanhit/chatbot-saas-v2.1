package com.chatbot.core.training.dto;

import lombok.Builder;

@Builder
public record CreateTrainingMaterialRequest(
        String title,
        String description,
        String content,
        String type,
        Long categoryId,
        Integer estimatedDurationMinutes,
        Boolean isMandatory
) {}
