package com.chatbot.core.message.store.takeover.dto;

/**
 * Response cho takeover status của một conversation.
 */
public record TakeoverStatusResponse(
        Long conversationId,
        Boolean isTakenOver,
        String agentId,
        String status
) {}
