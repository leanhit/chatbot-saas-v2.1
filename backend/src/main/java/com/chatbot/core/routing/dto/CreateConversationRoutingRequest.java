package com.chatbot.core.routing.dto;

import com.chatbot.core.routing.model.ConversationRouting;
import jakarta.validation.constraints.NotNull;
import lombok.Builder;

@Builder
public record CreateConversationRoutingRequest(
        @NotNull(message = "Conversation ID is required")
        Long conversationId,
        @NotNull(message = "Routing status is required")
        ConversationRouting.RoutingStatus routingStatus,
        Long assignedAgentId,
        Long assignedTeamId,
        Long routingRuleId,
        Integer priority,
        Integer queuePosition
) {
    public CreateConversationRoutingRequest {
        if (priority == null) {
            priority = 5;
        }
    }
}
