package com.chatbot.core.training.dto;

import lombok.Builder;
import com.chatbot.core.training.model.AgentTrainingProgress;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

@Builder
public record AgentTrainingProgressRequest(
        AgentTrainingProgress.ProgressStatus status,
        Integer progress,
        Integer quizScore,
        String startedAt,
        String completedAt,
        Integer timeSpentSeconds,
        String notes
) {}
