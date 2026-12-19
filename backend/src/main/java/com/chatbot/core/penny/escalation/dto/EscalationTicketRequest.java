package com.chatbot.core.penny.escalation.dto;

import jakarta.validation.constraints.NotBlank;

public record EscalationTicketRequest(
        @NotBlank(message = "userId is required")
        String userId,
        @NotBlank(message = "conversationId is required")
        String conversationId,
        String reason,
        String status,
        String priority,
        String assignedAgentId,
        Double confidenceScore,
        String metadata,
        String resolutionNotes
) {}
