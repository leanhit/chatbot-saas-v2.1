package com.chatbot.core.routing.dto;

import com.chatbot.core.routing.model.RoutingRule;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Builder;

import java.util.Map;

@Builder
public record CreateRoutingRuleRequest(
        @NotBlank(message = "Name is required")
        String name,
        String description,
        @NotNull(message = "Rule type is required")
        RoutingRule.RoutingRuleType ruleType,
        @NotNull(message = "Priority is required")
        Integer priority,
        @NotNull(message = "Target type is required")
        RoutingRule.TargetType targetType,
        Long targetAgentId,
        Long targetTeamId,
        Long targetSkillId,
        Map<String, Object> conditions,
        Integer maxConcurrentConversations,
        Boolean isActive,
        Boolean isDefault
) {
    public CreateRoutingRuleRequest {
        if (isActive == null) {
            isActive = true;
        }
        if (isDefault == null) {
            isDefault = false;
        }
    }
}
