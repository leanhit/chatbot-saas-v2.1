package com.chatbot.core.message.store.takeover.dto;

/**
 * Item trong danh sách active takeovers.
 * agentAssignedId giữ Object để tương thích contract cũ (number hoặc "").
 */
public record ActiveTakeoverResponse(
        Long conversationId,
        String externalUserId,
        String userName,
        Object agentAssignedId,
        String status,
        String takenAt
) {}
