package com.chatbot.core.training.dto;

import lombok.Builder;
import com.chatbot.core.training.model.AgentOnboardingTask;
import jakarta.validation.constraints.NotBlank;

@Builder
public record AgentOnboardingTaskRequest(
        String title,
        String description,
        AgentOnboardingTask.TaskType type,
        Long trainingId,
        Boolean required,
        Integer displayOrder,
        AgentOnboardingTask.TaskStatus status,
        Integer estimatedDurationMinutes,
        String instructions,
        String externalUrl
) {}
