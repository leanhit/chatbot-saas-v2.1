package com.chatbot.core.webchat.mapper;

import com.chatbot.core.message.store.model.Message;
import com.chatbot.core.webchat.dto.WebChatMessageResponse;
import com.chatbot.core.webchat.dto.WebWidgetResponse;
import com.chatbot.core.webchat.model.WebWidgetConnection;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;

class WebChatMapperTest {

    private final WebChatMapper mapper = new WebChatMapper();

    @Test
    void mapsWidgetResponseWithoutExposingPersistenceFields() throws Exception {
        UUID id = UUID.fromString("13814000-1dd2-11b2-8000-000000000001");
        LocalDateTime createdAt = LocalDateTime.of(2025, 1, 2, 3, 4, 5, 123_000_000);
        WebWidgetConnection connection = WebWidgetConnection.builder()
                .id(id)
                .name("Support")
                .publicKey("ww_public")
                .botId("bot-1")
                .allowedDomains("example.test")
                .welcomeMessage("Hello")
                .isActive(true)
                .isEnabled(false)
                .build();
        connection.setCreatedAt(createdAt);

        WebWidgetResponse response = mapper.toWidgetResponse(connection);

        assertEquals(id, response.id());
        assertEquals("ww_public", response.publicKey());
        assertEquals("Support", response.name());
        assertEquals("bot-1", response.botId());
        assertEquals("example.test", response.allowedDomains());
        assertEquals("Hello", response.welcomeMessage());
        assertEquals(true, response.isActive());
        assertEquals(false, response.isEnabled());
        assertEquals(createdAt, response.createdAt());
        assertNull(mapper.toWidgetResponse(null));

        ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());
        String json = objectMapper.writeValueAsString(response);
        assertEquals("\"2025-01-02T03:04:05.123Z\"", objectMapper.readTree(json).get("createdAt").toString());
        assertFalse(json.contains("tenantId"));
        assertFalse(json.contains("ownerId"));
    }

    @Test
    void mapsMessageResponseAndPreservesTimestampJsonFormat() throws Exception {
        LocalDateTime createdAt = LocalDateTime.of(2025, 2, 3, 4, 5, 6, 789_000_000);
        Message message = Message.builder()
                .id(42L)
                .sender("bot")
                .content("Welcome")
                .messageType("TEXT")
                .build();
        message.setCreatedAt(createdAt);

        WebChatMessageResponse response = mapper.toMessageResponse(message);

        assertEquals(42L, response.id());
        assertEquals("bot", response.sender());
        assertEquals("Welcome", response.content());
        assertEquals("TEXT", response.messageType());
        assertEquals(createdAt, response.createdAt());

        ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());
        String json = objectMapper.writeValueAsString(response);
        assertEquals("\"2025-02-03T04:05:06.789Z\"", objectMapper.readTree(json).get("createdAt").toString());
    }
}
