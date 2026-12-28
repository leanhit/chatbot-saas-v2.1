package com.chatbot.core.message.store.takeover.dto;

/**
 * Response cho assign/release conversation.
 * agentAssignedId giữ Object để tương thích contract cũ (number hoặc "").
 */
public record ConversationAssignmentResponse(
        String message,
        Long conversationId,
        Object agentAssignedId,
        Boolean isTakenOver
) {}
