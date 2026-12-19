package com.chatbot.core.training.dto;

import lombok.Builder;

@Builder
public record TrainingResponse(
        Long id,
        String title,
        String status,
        String message
) {}
