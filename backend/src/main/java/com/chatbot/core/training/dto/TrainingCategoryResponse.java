package com.chatbot.core.training.dto;

import lombok.Builder;

@Builder
public record TrainingCategoryResponse(
        Long id,
        String name,
        String description
) {}
