package com.chatbot.core.message.store.dto;

import com.chatbot.core.message.store.model.RoutingRule;
import jakarta.validation.constraints.NotBlank;

import java.util.Map;

public record RoutingRuleRequest(
        @NotBlank(message = "name is required")
        String name,
        String description,
        Integer priority,
        Map<String, Object> conditions,
        Map<String, Object> action,
        Boolean active,
        RoutingRule.RoutingRuleType ruleType
) {}
