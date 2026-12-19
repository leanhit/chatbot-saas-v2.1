package com.chatbot.core.training.dto;

import lombok.Builder;

@Builder
public record AgentTrainingSummary(
        Long agentId,
        String agentName,
        String agentEmail,
        Integer onboardingProgress,
        Integer trainingProgress,
        Integer averageScore,
        String certification,
        String trainingStatus
) {}
