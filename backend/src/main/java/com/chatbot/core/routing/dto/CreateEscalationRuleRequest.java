package com.chatbot.core.routing.dto;

import com.chatbot.core.routing.model.EscalationRule;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Builder;

import java.util.Map;

@Builder
public record CreateEscalationRuleRequest(
        @NotBlank(message = "Name is required")
        String name,
        String description,
        @NotNull(message = "Trigger type is required")
        EscalationRule.TriggerType triggerType,
        String triggerValue,
        Integer thresholdValue,
        Integer timeThresholdMinutes,
        Map<String, Object> conditions,
        @NotNull(message = "Escalation action is required")
        EscalationRule.EscalationAction escalationAction,
        Long escalateToAgentId,
        Long escalateToTeamId,
        Boolean escalateToSupervisor,
        Boolean notifySupervisor,
        @NotNull(message = "Priority is required")
        Integer priority,
        Boolean isActive
) {
    public CreateEscalationRuleRequest {
        if (escalateToSupervisor == null) {
            escalateToSupervisor = false;
        }
        if (notifySupervisor == null) {
            notifySupervisor = true;
        }
        if (isActive == null) {
            isActive = true;
        }
    }
}
