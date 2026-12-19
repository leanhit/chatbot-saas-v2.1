package com.chatbot.core.routing.dto;

import com.chatbot.core.routing.model.RoutingRule;
import lombok.Builder;

import java.time.LocalDateTime;
import java.util.Map;

@Builder
public record RoutingRuleConfigResponse(
        Long id,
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
        Boolean isDefault,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {}
