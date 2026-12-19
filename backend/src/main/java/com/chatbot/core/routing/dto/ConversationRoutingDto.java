package com.chatbot.core.routing.dto;

import com.chatbot.core.routing.model.ConversationRouting;
import lombok.Builder;

import java.time.LocalDateTime;

@Builder
public record ConversationRoutingDto(
        Long id,
        Long conversationId,
        ConversationRouting.RoutingStatus routingStatus,
        Long assignedAgentId,
        Long assignedTeamId,
        Long routingRuleId,
        Integer priority,
        Integer queuePosition,
        LocalDateTime assignedAt,
        LocalDateTime escalatedAt,
        Long escalationRuleId,
        Long escalatedFromAgentId,
        Long escalatedToAgentId,
        String escalationReason,
        Integer waitTimeSeconds,
        Integer handlingTimeSeconds,
        Boolean isEscalated,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {}
