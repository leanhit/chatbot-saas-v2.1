package com.chatbot.core.training.dto;

import lombok.Builder;

@Builder
public record TrainingDashboardStats(
        Long totalAgents,
        Long activeTraining,
        Long completedTraining,
        Long certifiedAgents
) {}
