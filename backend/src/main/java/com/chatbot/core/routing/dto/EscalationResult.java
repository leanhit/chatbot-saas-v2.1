package com.chatbot.core.routing.dto;

import lombok.Builder;

import java.time.LocalDateTime;
import java.util.Map;

@Builder
public record EscalationResult(
        Long conversationId,
        boolean escalated,
        Long escalatedToAgentId,
        Long escalatedToTeamId,
        boolean escalatedToSupervisor,
        Long escalationRuleId,
        String escalationAction,
        LocalDateTime escalatedAt,
        String reason
) {}
