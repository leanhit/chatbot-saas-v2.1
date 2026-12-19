package com.chatbot.core.customer.dto;

import lombok.Builder;

import java.time.LocalDateTime;

@Builder
public record CustomerNoteResponse(
    Long id,
    Long customerProfileId,
    String authorId,
    String authorName,
    String content,
    LocalDateTime createdAt
) {
}
