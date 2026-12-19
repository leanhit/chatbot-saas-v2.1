package com.chatbot.core.training.dto;

import lombok.Builder;
import com.chatbot.core.training.model.AgentTrainingProgress;

@Builder
public record AgentTrainingProgressResponse(
        Long id,
        Long agentId,
        Long trainingId,
        String status,
        Integer progress,
        Integer quizScore,
        String startedAt,
        String completedAt,
        Integer timeSpentSeconds,
        String notes
) {}
