package com.chatbot.core.customer.dto;

import lombok.Builder;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

@Builder
public record CreateFeedbackRequest(
        @NotNull(message = "customerProfileId is required")
        Long customerProfileId,
        Long conversationId,
        String type,
        String source,
        @Min(1) @Max(5)
        Integer rating,
        String comment,
        String category,
        Boolean isAnonymous
) {}
