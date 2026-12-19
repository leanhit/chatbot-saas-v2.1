package com.chatbot.core.message.decision.dto;

/**
 * Response cho release conversation.
 */
public record ReleaseResultResponse(
        String message,
        Long conversationId,
        Boolean isTakenOver,
        Long releasedAt
) {}
