package com.chatbot.core.training.dto;

import lombok.Builder;

@Builder
public record OnboardingStatusResponse(
        Boolean isComplete,
        Double completionPercentage,
        Long completedTasks,
        Long totalRequiredTasks
) {}
