package com.chatbot.core.training.dto;

import lombok.Builder;

@Builder
public record CompleteTrainingRequest(
        Integer quizScore,
        String quizAnswers
) {}
