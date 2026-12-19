package com.chatbot.core.penny.escalation.mapper;

import com.chatbot.core.penny.escalation.dto.EscalationTicketResponse;
import com.chatbot.core.penny.escalation.EscalationTicket;
import org.springframework.stereotype.Component;

/**
 * Mapping EscalationTicket → EscalationTicketResponse.
 */
@Component
public class EscalationTicketMapper {

    public EscalationTicketResponse toResponse(EscalationTicket t) {
        if (t == null) return null;
        return EscalationTicketResponse.builder()
                .id(t.getId())
                .botId(t.getBotId())
                .tenantId(t.getTenantId())
                .userId(t.getUserId())
                .conversationId(t.getConversationId())
                .reason(t.getReason())
                .status(t.getStatus())
                .assignedAgentId(t.getAssignedAgentId())
                .priority(t.getPriority())
                .confidenceScore(t.getConfidenceScore())
                .metadata(t.getMetadata())
                .createdAt(t.getCreatedAt())
                .resolvedAt(t.getResolvedAt())
                .resolutionNotes(t.getResolutionNotes())
                .build();
    }
}
