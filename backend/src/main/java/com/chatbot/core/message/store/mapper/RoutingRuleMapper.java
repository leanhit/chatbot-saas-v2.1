package com.chatbot.core.message.store.mapper;

import com.chatbot.core.message.store.dto.RoutingRuleResponse;
import com.chatbot.core.message.store.model.RoutingRule;
import org.springframework.stereotype.Component;

/**
 * Mapping RoutingRule → RoutingRuleResponse.
 */
@Component
public class RoutingRuleMapper {

    public RoutingRuleResponse toResponse(RoutingRule r) {
        if (r == null) return null;
        return RoutingRuleResponse.builder()
                .id(r.getId()).name(r.getName()).description(r.getDescription()).priority(r.getPriority()).conditions(r.getConditions()).action(r.getAction()).active(r.getActive()).ruleType(r.getRuleType() != null ? r.getRuleType().name() : null).createdAt(r.getCreatedAt()).updatedAt(r.getUpdatedAt()).tenantId(r.getTenantId())
                .build();
    }
}
