package com.chatbot.core.training.dto;

import lombok.Builder;

@Builder
public record TrainingCategoryRequest(
        String name,
        String description
) {}
