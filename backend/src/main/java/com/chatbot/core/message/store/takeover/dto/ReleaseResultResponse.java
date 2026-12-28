package com.chatbot.core.message.store.takeover.dto;

/**
 * Response cho release conversation.
 */
public record ReleaseResultResponse(
        String message,
        Long conversationId,
        Boolean isTakenOver,
        Long releasedAt
) {}
