package com.chatbot.core.training.dto;

import lombok.Builder;
import com.chatbot.core.training.model.TrainingMaterial;
import jakarta.validation.constraints.NotBlank;
import java.util.Set;

@Builder
public record TrainingMaterialRequest(
        String title,
        String description,
        String content,
        TrainingMaterial.TrainingType type,
        Long categoryId,
        TrainingMaterial.TrainingStatus status,
        Integer estimatedDurationMinutes,
        Set<String> requiredSkills,
        TrainingMaterial.DifficultyLevel difficultyLevel,
        Boolean isMandatory,
        Integer sequenceOrder,
        Integer passScoreThreshold,
        String quizQuestions,
        String externalUrl,
        String fileUrl
) {}
