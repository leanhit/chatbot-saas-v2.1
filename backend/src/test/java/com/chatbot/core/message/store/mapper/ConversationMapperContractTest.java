package com.chatbot.core.message.store.mapper;

import com.chatbot.core.message.store.dto.ConversationResponse;
import com.chatbot.core.message.store.model.Channel;
import com.chatbot.core.message.store.model.Conversation;
import com.chatbot.core.message.store.model.ConversationStatus;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ConversationMapperContractTest {

    @Test
    void mapsConversationFieldsAndPreservesLegacyUtcTimestampFormat() {
        LocalDateTime timestamp = LocalDateTime.of(2026, 12, 17, 16, 30, 45);
        Conversation conversation = new Conversation();
        conversation.setId(10L);
        conversation.setOwnerId("owner");
        conversation.setExternalUserId("external-user");
        conversation.setUserName("Customer");
        conversation.setStatus(ConversationStatus.OPEN);
        conversation.setChannel(Channel.FACEBOOK);
        conversation.setLastMessageId(99L);
        conversation.setIsClosedByAgent(false);
        conversation.setIsTakenOverByAgent(true);
        conversation.setCreatedAt(timestamp);
        conversation.setUpdatedAt(timestamp);
        conversation.setResolutionTime(timestamp);

        ConversationResponse response = new ConversationMapper().toDto(conversation);
        JsonNode json = new ObjectMapper()
                .registerModule(new JavaTimeModule())
                .valueToTree(response);

        assertEquals(10L, response.id());
        assertEquals("owner", response.ownerId());
        assertEquals("external-user", response.externalUserId());
        assertEquals("Customer", response.userName());
        assertEquals(ConversationStatus.OPEN.getValue(), response.status());
        assertEquals("FACEBOOK", response.channel());
        assertEquals(99L, response.lastMessageId());
        assertEquals(false, response.isClosedByAgent());
        assertEquals(true, response.isTakenOverByAgent());
        assertEquals("2026-12-17T16:30:45.000Z", json.path("createdAt").asText());
        assertEquals("2026-12-17T16:30:45.000Z", json.path("updatedAt").asText());
        assertEquals("2026-12-17T16:30:45.000Z", json.path("resolutionTime").asText());
    }
}
