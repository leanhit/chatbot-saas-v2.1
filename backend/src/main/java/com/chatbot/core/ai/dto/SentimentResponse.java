package com.chatbot.core.ai.dto;

import lombok.Builder;

import java.time.LocalDateTime;

@Builder
public record SentimentResponse(
    Long id,
    Long conversationId,
    Long messageId,
    Double score,
    String label,
    String source,
    LocalDateTime createdAt
) {
}
