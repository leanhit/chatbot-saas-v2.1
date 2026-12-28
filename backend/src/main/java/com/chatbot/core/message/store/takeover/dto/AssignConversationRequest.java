package com.chatbot.core.message.store.takeover.dto;

import jakarta.validation.constraints.Positive;

public record AssignConversationRequest(
        @Positive
        Long agentId
) {}
