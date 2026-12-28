package com.chatbot.core.routing.dto;

import com.chatbot.core.routing.model.RoutingRule;
import lombok.Builder;

import java.util.Map;

@Builder
public record UpdateRoutingRuleRequest(
        String name,
        String description,
        RoutingRule.RoutingRuleType ruleType,
        Integer priority,
        RoutingRule.TargetType targetType,
        Long targetAgentId,
        Long targetTeamId,
        Long targetSkillId,
        Map<String, Object> conditions,
        Integer maxConcurrentConversations,
        Boolean isActive,
        Boolean isDefault
) {}
