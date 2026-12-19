package com.chatbot.core.message.store.dto;

import lombok.Builder;

import java.time.LocalDateTime;
import java.util.Map;

@Builder
public record RoutingRuleResponse(
        Long id,
        String name,
        String description,
        Integer priority,
        Map<String, Object> conditions,
        Map<String, Object> action,
        Boolean active,
        String ruleType,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        Long tenantId
) {}
