package com.chatbot.core.message.decision.dto;

/**
 * Response cho takeover conversation.
 */
public record TakeoverResultResponse(
        String message,
        Long conversationId,
        Boolean isTakenOver,
        Long takenAt
) {}
