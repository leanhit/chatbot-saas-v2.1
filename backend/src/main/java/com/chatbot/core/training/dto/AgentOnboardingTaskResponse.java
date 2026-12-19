package com.chatbot.core.training.dto;

import lombok.Builder;
import com.chatbot.core.training.model.AgentOnboardingTask;

@Builder
public record AgentOnboardingTaskResponse(
        Long id,
        String title,
        String description,
        String type,
        Long trainingId,
        Boolean required,
        Integer displayOrder,
        String status,
        Integer estimatedDurationMinutes,
        String instructions,
        String externalUrl
) {}
