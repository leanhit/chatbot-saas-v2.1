package com.chatbot.core.ai.dto;

import lombok.Builder;

import java.time.LocalDateTime;

@Builder
public record AiSuggestionResponse(
    Long id,
    Long conversationId,
    Long agentId,
    String suggestionText,
    Double confidence,
    String provider,
    String model,
    String status,
    String responseNote,
    LocalDateTime respondedAt,
    LocalDateTime createdAt
) {
}
