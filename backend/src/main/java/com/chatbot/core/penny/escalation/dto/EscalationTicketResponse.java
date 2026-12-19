package com.chatbot.core.penny.escalation.dto;

import com.chatbot.core.penny.escalation.EscalationTicket;
import lombok.Builder;

import java.time.LocalDateTime;
import java.util.UUID;

@Builder
public record EscalationTicketResponse(
        UUID id,
        UUID botId,
        Long tenantId,
        String userId,
        String conversationId,
        String reason,
        String status,
        String assignedAgentId,
        String priority,
        Double confidenceScore,
        String metadata,
        LocalDateTime createdAt,
        LocalDateTime resolvedAt,
        String resolutionNotes
) {}
