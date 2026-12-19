package com.chatbot.core.routing.dto;

import lombok.Builder;

import java.time.LocalDateTime;
import java.util.Map;

@Builder
public record RoutingAssignmentResult(
        Long conversationId,
        boolean assigned,
        Long assignedAgentId,
        Long assignedTeamId,
        Long routingRuleId,
        String routingStrategy,
        LocalDateTime assignedAt,
        String reason
) {}
