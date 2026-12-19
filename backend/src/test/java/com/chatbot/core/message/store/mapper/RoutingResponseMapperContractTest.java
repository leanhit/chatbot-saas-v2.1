package com.chatbot.core.message.store.mapper;

import com.chatbot.core.message.store.dto.EscalationTierResponse;
import com.chatbot.core.message.store.dto.RoutingRuleResponse;
import com.chatbot.core.message.store.dto.SLAConfigurationResponse;
import com.chatbot.core.message.store.model.EscalationTier;
import com.chatbot.core.message.store.model.RoutingRule;
import com.chatbot.core.message.store.model.SLAConfiguration;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class RoutingResponseMapperContractTest {

    @Test
    void mapsRoutingRuleContractAndNullRule() {
        LocalDateTime createdAt = LocalDateTime.of(2025, 1, 1, 2, 3, 4);
        LocalDateTime updatedAt = LocalDateTime.of(2025, 1, 2, 2, 3, 4);
        RoutingRule rule = RoutingRule.builder()
                .id(10L)
                .name("VIP routing")
                .description("Route VIP customers")
                .priority(5)
                .conditions(Map.of("customerTier", "VIP"))
                .action(Map.of("assignTo", "agent"))
                .active(true)
                .ruleType(RoutingRule.RoutingRuleType.ROUTE_TO_QUEUE)
                .tenantId(7L)
                .build();
        rule.setCreatedAt(createdAt);
        rule.setUpdatedAt(updatedAt);

        RoutingRuleResponse response = new RoutingRuleMapper().toResponse(rule);

        assertEquals(10L, response.id());
        assertEquals("VIP routing", response.name());
        assertEquals(5, response.priority());
        assertEquals(Map.of("customerTier", "VIP"), response.conditions());
        assertEquals(Map.of("assignTo", "agent"), response.action());
        assertEquals(true, response.active());
        assertEquals("ROUTE_TO_QUEUE", response.ruleType());
        assertEquals(createdAt, response.createdAt());
        assertEquals(updatedAt, response.updatedAt());
        assertEquals(7L, response.tenantId());
        assertNull(new RoutingRuleMapper().toResponse(null));
    }

    @Test
    void mapsEscalationAndSlaContracts() {
        EscalationTier tier = EscalationTier.builder()
                .id(20L)
                .level(2)
                .name("Team lead")
                .timeoutSeconds(900L)
                .active(true)
                .description("Team lead escalation")
                .requiredRole("TEAM_LEAD")
                .tenantId(7L)
                .build();
        EscalationTierResponse tierResponse = new EscalationTierMapper().toResponse(tier);
        assertEquals(20L, tierResponse.id());
        assertEquals(2, tierResponse.level());
        assertEquals(900L, tierResponse.timeoutSeconds());
        assertEquals("TEAM_LEAD", tierResponse.requiredRole());
        assertEquals(7L, tierResponse.tenantId());
        assertNull(new EscalationTierMapper().toResponse(null));

        SLAConfiguration sla = SLAConfiguration.builder()
                .id(30L)
                .customerTier("VIP")
                .expectedResponseTime(300L)
                .maxBreachCount(3)
                .active(false)
                .description("VIP SLA")
                .tenantId(7L)
                .build();
        SLAConfigurationResponse slaResponse = new SLAConfigurationMapper().toResponse(sla);
        assertEquals(30L, slaResponse.id());
        assertEquals("VIP", slaResponse.customerTier());
        assertEquals(300L, slaResponse.expectedResponseTime());
        assertEquals(3, slaResponse.maxBreachCount());
        assertEquals(false, slaResponse.active());
        assertEquals(7L, slaResponse.tenantId());
        assertNull(new SLAConfigurationMapper().toResponse(null));
    }
}
