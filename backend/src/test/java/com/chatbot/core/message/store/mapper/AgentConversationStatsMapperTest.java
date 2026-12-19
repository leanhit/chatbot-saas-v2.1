package com.chatbot.core.message.store.mapper;

import com.chatbot.core.message.store.dto.AgentConversationStatsResponse;
import com.chatbot.core.message.store.model.Agent;
import org.junit.jupiter.api.Test;

import java.sql.Date;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AgentConversationStatsMapperTest {

    private final AgentConversationStatsMapper mapper = new AgentConversationStatsMapper();

    @Test
    void mapsDailyStatPointAndResponseFields() {
        AgentConversationStatsResponse.DailyStatPoint point =
                mapper.toDailyStatPoint(new Object[]{
                        Date.valueOf(LocalDate.of(2025, 1, 2)), 15L, 10L
                });

        assertEquals("2025-01-02", point.date());
        assertEquals(15L, point.total());
        assertEquals(10L, point.resolved());

        Agent agent = Agent.builder()
                .id(7L)
                .name("Agent One")
                .currentLoad(3)
                .build();

        AgentConversationStatsResponse response = mapper.toResponse(
                7L, agent, "30d",
                20L, 12L, 5L, 3L,
                60.0, 42.5, 4.8, 2L,
                List.of(point)
        );

        assertEquals(7L, response.agentId());
        assertEquals("Agent One", response.agentName());
        assertEquals("30d", response.period());
        assertEquals(20L, response.totalConversations());
        assertEquals(12L, response.resolvedCount());
        assertEquals(60.0, response.resolutionRate());
        assertEquals(42.5, response.avgFirstResponseSeconds());
        assertEquals(4.8, response.csatScore());
        assertEquals(2L, response.slaBreachCount());
        assertEquals(3, response.activeConversations());
        assertEquals(List.of(point), response.dailyStats());
    }
}
