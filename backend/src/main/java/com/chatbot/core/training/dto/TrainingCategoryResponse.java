package com.chatbot.core.training.dto;

import lombok.Builder;
import com.chatbot.core.training.model.TrainingCategory;

@Builder
public record TrainingCategoryResponse(
        Long id,
        String name,
        String description
) {}
