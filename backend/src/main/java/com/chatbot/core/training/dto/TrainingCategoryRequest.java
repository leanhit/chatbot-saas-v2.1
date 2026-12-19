package com.chatbot.core.training.dto;

import lombok.Builder;
import jakarta.validation.constraints.NotBlank;

@Builder
public record TrainingCategoryRequest(
        String name,
        String description
) {}
