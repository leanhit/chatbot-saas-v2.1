package com.chatbot.core.training.dto;

import lombok.Builder;

@Builder
public record UpdateTrainingProgressRequest(
        Integer progress,
        String notes
) {}
