package com.chatbot.core.message.store.mapper;

import com.chatbot.core.message.store.dto.MessageResponse;
import com.chatbot.core.message.store.model.Message;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertNull;

class MessageMapperContractTest {

    @Test
    void preservesLegacyMineJsonProperty() {
        Message message = new Message();
        message.setId(5L);
        message.setSender("bot");
        message.setContent("Hello");

        MessageResponse response = new MessageMapper().toDto(message, true);
        JsonNode json = new ObjectMapper().valueToTree(response);

        assertEquals(5L, json.path("id").asLong());
        assertTrue(json.path("mine").asBoolean());
        assertFalse(json.has("isMine"));
    }

    @Test
    void mapsMessageConversationAndReadFieldsWithoutExposingTenantId() {
        Message message = new Message();
        message.setId(5L);
        message.setConversationId(42L);
        message.setIsRead(true);
        message.setTenantId(7L);

        MessageResponse response = new MessageMapper().toDto(message, false);

        assertEquals(42L, response.conversationId());
        assertTrue(response.isRead());
        assertNull(response.tenantId());
    }
}
