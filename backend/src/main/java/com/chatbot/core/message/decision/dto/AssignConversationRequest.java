package com.chatbot.core.message.decision.dto;

import jakarta.validation.constraints.Positive;

public record AssignConversationRequest(
        @Positive
        Long agentId
) {}
