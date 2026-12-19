package com.chatbot.core.routing.dto;

import com.chatbot.core.routing.model.ConversationRouting;
import jakarta.validation.constraints.NotNull;
import lombok.Builder;

@Builder
public record UpdateConversationRoutingRequest(
        @NotNull(message = "Routing status is required")
        ConversationRouting.RoutingStatus routingStatus,
        Long assignedAgentId,
        Long assignedTeamId,
        Long routingRuleId,
        Integer priority,
        Integer queuePosition,
        Integer handlingTimeSeconds
) {}
