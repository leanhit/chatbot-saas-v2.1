package com.chatbot.core.message.store.takeover.mapper;

import com.chatbot.core.message.store.takeover.dto.ActiveTakeoverResponse;
import com.chatbot.core.message.store.takeover.dto.TakeoverStatusResponse;
import com.chatbot.core.message.store.model.Conversation;
import com.chatbot.core.message.store.model.ConversationStatus;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;

class TakeoverResponseMapperTest {

    private final TakeoverResponseMapper mapper = new TakeoverResponseMapper();

    @Test
    void mapsTakeoverStatusAndPreservesLegacyDefaults() {
        Conversation conversation = Conversation.builder()
                .id(12L)
                .isTakenOverByAgent(true)
                .agentAssignedId(34L)
                .status(ConversationStatus.ACTIVE_AGENT)
                .build();

        TakeoverStatusResponse response = mapper.toStatusResponse(12L, conversation);

        assertEquals(12L, response.conversationId());
        assertEquals(true, response.isTakenOver());
        assertEquals("34", response.agentId());
        assertEquals("ACTIVE_AGENT", response.status());

        Conversation emptyConversation = Conversation.builder().build();
        TakeoverStatusResponse defaultResponse = mapper.toStatusResponse(13L, emptyConversation);
        assertEquals(false, defaultResponse.isTakenOver());
        assertEquals("", defaultResponse.agentId());
        assertEquals("open", defaultResponse.status());
    }

    @Test
    void mapsActiveTakeoverAndPreservesNullHandlingAndTimestamp() {
        LocalDateTime updatedAt = LocalDateTime.of(2025, 1, 2, 3, 4, 5);
        Conversation conversation = Conversation.builder()
                .id(12L)
                .externalUserId("external-user")
                .userName("Customer")
                .agentAssignedId(34L)
                .status(ConversationStatus.ACTIVE_AGENT)
                .build();
        conversation.setUpdatedAt(updatedAt);

        ActiveTakeoverResponse response = mapper.toActiveTakeoverResponse(conversation);

        assertEquals(12L, response.conversationId());
        assertEquals("external-user", response.externalUserId());
        assertEquals("Customer", response.userName());
        assertEquals(34L, response.agentAssignedId());
        assertEquals("ACTIVE_AGENT", response.status());
        assertEquals(updatedAt.toString(), response.takenAt());

        ActiveTakeoverResponse nullValuesResponse = mapper.toActiveTakeoverResponse(Conversation.builder().build());
        assertEquals("", nullValuesResponse.userName());
        assertEquals("", nullValuesResponse.agentAssignedId());
        assertEquals(null, nullValuesResponse.status());
        assertEquals("", nullValuesResponse.takenAt());
    }
}
