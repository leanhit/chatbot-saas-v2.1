package com.chatbot.core.training.mapper;

import com.chatbot.core.message.store.model.Agent;
import com.chatbot.core.training.dto.AgentTrainingSummary;
import com.chatbot.core.training.dto.TrainingDashboardStats;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class TrainingMapperTest {

    private final TrainingMapper mapper = new TrainingMapper();

    @Test
    void mapsTrainingDashboardAggregate() {
        TrainingDashboardStats response = mapper.toDashboardStats(20L, 8L, 12L, 5L);

        assertEquals(20L, response.totalAgents());
        assertEquals(8L, response.activeTraining());
        assertEquals(12L, response.completedTraining());
        assertEquals(5L, response.certifiedAgents());
    }

    @Test
    void mapsAgentTrainingSummaryWithoutChangingTenantVisibleFields() {
        Agent agent = Agent.builder()
                .id(7L)
                .name("Agent One")
                .email("agent@example.test")
                .build();

        AgentTrainingSummary response = mapper.toAgentTrainingSummary(
                agent, 75, 60, 82, "Pro", "IN_PROGRESS"
        );

        assertEquals(7L, response.agentId());
        assertEquals("Agent One", response.agentName());
        assertEquals("agent@example.test", response.agentEmail());
        assertEquals(75, response.onboardingProgress());
        assertEquals(60, response.trainingProgress());
        assertEquals(82, response.averageScore());
        assertEquals("Pro", response.certification());
        assertEquals("IN_PROGRESS", response.trainingStatus());
    }
}
