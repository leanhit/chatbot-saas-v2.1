package com.chatbot.core.message.store.takeover.dto;

/**
 * Response cho takeover conversation.
 */
public record TakeoverResultResponse(
        String message,
        Long conversationId,
        Boolean isTakenOver,
        Long takenAt
) {}
