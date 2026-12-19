package com.chatbot.core.message.store.mapper;

import com.chatbot.core.message.store.dto.AgentResponse;
import com.chatbot.core.message.store.model.Agent;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AgentMapperTest {

    @Test
    void mapsAgentAndPreservesTimestampJsonFormat() {
        LocalDateTime timestamp = LocalDateTime.of(2026, 12, 17, 15, 30, 45);
        Agent agent = Agent.builder()
                .id(1L)
                .userId(2L)
                .name("Agent One")
                .email("agent@example.test")
                .role(Agent.AgentRole.AGENT)
                .status(Agent.AgentStatus.ONLINE)
                .currentLoad(2)
                .maxConcurrentConversations(8)
                .skills(Set.of("support"))
                .assignmentPreferences("{\"language\":\"vi\"}")
                .active(true)
                .bio("Support agent")
                .phoneNumber("+10000000000")
                .avatarUrl("https://example.test/avatar.png")
                .build();
        agent.setTenantId(7L);
        agent.setCreatedAt(timestamp);
        agent.setUpdatedAt(timestamp);
        agent.setLastActivityAt(timestamp);

        AgentResponse response = new AgentMapper().toResponse(agent);
        JsonNode json = new ObjectMapper()
                .registerModule(new JavaTimeModule())
                .valueToTree(response);

        assertEquals(1L, response.id());
        assertEquals(2L, response.userId());
        assertEquals("AGENT", response.role());
        assertEquals("ONLINE", response.status());
        assertEquals(2, response.currentLoad());
        assertEquals(Set.of("support"), response.skills());
        assertEquals(7L, response.tenantId());
        assertEquals("2026-12-17T15:30:45.000Z", json.path("createdAt").asText());
        assertEquals("2026-12-17T15:30:45.000Z", json.path("updatedAt").asText());
        assertEquals("2026-12-17T15:30:45.000Z", json.path("lastActivityAt").asText());
    }
}
