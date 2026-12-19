package com.chatbot.core.training.dto;

import lombok.Builder;
import com.chatbot.core.training.model.TrainingMaterial;
import java.util.Set;

@Builder
public record TrainingMaterialResponse(
        Long id,
        String title,
        String description,
        String content,
        String type,
        Long categoryId,
        String status,
        Integer estimatedDurationMinutes,
        Set<String> requiredSkills,
        String difficultyLevel,
        Boolean isMandatory,
        Integer sequenceOrder,
        Integer passScoreThreshold,
        String quizQuestions,
        String externalUrl,
        String fileUrl
) {}
