package com.chatbot.core.routing.dto;

import com.chatbot.core.routing.model.EscalationRule;
import lombok.Builder;

import java.time.LocalDateTime;
import java.util.Map;

@Builder
public record EscalationRuleResponse(
        Long id,
        String name,
        String description,
        EscalationRule.TriggerType triggerType,
        String triggerValue,
        Integer thresholdValue,
        Integer timeThresholdMinutes,
        Map<String, Object> conditions,
        EscalationRule.EscalationAction escalationAction,
        Long escalateToAgentId,
        Long escalateToTeamId,
        Boolean escalateToSupervisor,
        Boolean notifySupervisor,
        Integer priority,
        Boolean isActive,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {}
