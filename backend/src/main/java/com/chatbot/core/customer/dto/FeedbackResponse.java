package com.chatbot.core.customer.dto;

import java.time.LocalDateTime;

/**
 * Feedback response DTO (record).
 */
public record FeedbackResponse(
        Long id,
        Long customerProfileId,
        Long conversationId,
        String type,
        String source,
        Integer rating,
        String comment,
        String category,
        Boolean isAnonymous,
        LocalDateTime submittedAt,
        LocalDateTime reviewedAt,
        String reviewedBy,
        String status,
        String adminResponse,
        LocalDateTime responseAt
) {}
