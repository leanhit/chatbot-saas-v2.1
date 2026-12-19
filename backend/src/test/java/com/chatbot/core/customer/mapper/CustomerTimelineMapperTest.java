package com.chatbot.core.customer.mapper;

import com.chatbot.core.customer.dto.TimelineEventResponse;
import com.chatbot.core.customer.model.CustomerNote;
import com.chatbot.core.customer.model.Feedback;
import com.chatbot.core.message.store.model.Channel;
import com.chatbot.core.message.store.model.Conversation;
import com.chatbot.core.message.store.model.ConversationStatus;
import com.chatbot.core.message.store.model.Message;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class CustomerTimelineMapperTest {

    private final CustomerTimelineMapper mapper = new CustomerTimelineMapper();

    @Test
    void mapsConversationFields() {
        LocalDateTime createdAt = LocalDateTime.of(2026, 12, 17, 9, 0);
        Conversation conversation = new Conversation();
        conversation.setId(10L);
        conversation.setStatus(ConversationStatus.OPEN);
        conversation.setChannel(Channel.FACEBOOK);
        conversation.setCreatedAt(createdAt);

        TimelineEventResponse response = mapper.toConversationEvent(conversation);

        assertEquals("conv-10", response.id());
        assertEquals("conversation", response.type());
        assertEquals("Conversation #10", response.title());
        assertEquals("OPEN", response.description());
        assertEquals("FACEBOOK", response.badge());
        assertEquals(createdAt, response.timestamp());
        assertEquals(10L, response.referenceId());
    }

    @Test
    void mapsNullConversationEnumsAsNull() {
        TimelineEventResponse response = mapper.toConversationEvent(new Conversation());

        assertNull(response.description());
        assertNull(response.badge());
        assertNull(mapper.toConversationEvent(null));
    }

    @Test
    void appliesMessageFallbackAndTruncatesLongDescription() {
        Message message = new Message();
        message.setId(11L);
        message.setContent("x".repeat(205));

        TimelineEventResponse response = mapper.toMessageEvent(message);

        assertEquals("unknown message", response.title());
        assertEquals(201, response.description().length());
        assertEquals("…", response.description().substring(200));
        assertNull(response.badge());
        assertNull(mapper.toMessageEvent(null));
    }

    @Test
    void mapsFeedbackAndNoteFallbacks() {
        Feedback feedback = new Feedback();
        feedback.setId(12L);
        feedback.setRating(4);
        feedback.setComment("Good");

        CustomerNote note = new CustomerNote();
        note.setId(13L);
        note.setContent("Follow up");

        TimelineEventResponse feedbackResponse = mapper.toFeedbackEvent(feedback);
        TimelineEventResponse noteResponse = mapper.toNoteEvent(note);

        assertEquals("Rating 4/5 — GENERAL", feedbackResponse.title());
        assertEquals("4★", feedbackResponse.badge());
        assertEquals("Note by agent", noteResponse.title());
        assertEquals("Follow up", noteResponse.description());
        assertNull(mapper.toFeedbackEvent(null));
        assertNull(mapper.toNoteEvent(null));
    }
}
