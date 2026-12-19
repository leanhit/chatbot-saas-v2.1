package com.chatbot.core.customer.mapper;

import com.chatbot.core.customer.dto.FeedbackResponse;
import com.chatbot.core.customer.model.Feedback;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class FeedbackMapperTest {

    private final FeedbackMapper mapper = new FeedbackMapper();

    @Test
    void mapsFeedbackAndPreservesLegacyReadAtResponseField() {
        LocalDateTime submittedAt = LocalDateTime.of(2026, 12, 17, 9, 0);
        LocalDateTime readAt = submittedAt.plusHours(1);
        LocalDateTime responseAt = submittedAt.plusHours(2);
        Feedback feedback = Feedback.builder()
                .id(1L)
                .customerProfileId(2L)
                .conversationId(3L)
                .type(Feedback.FeedbackType.CONVERSATION)
                .source(Feedback.FeedbackSource.WEBCHAT)
                .rating(5)
                .comment("Helpful")
                .category("quality")
                .isAnonymous(false)
                .submittedAt(submittedAt)
                .readAt(readAt)
                .reviewedBy("admin")
                .status(Feedback.FeedbackStatus.RESPONDED)
                .adminResponse("Thank you")
                .responseAt(responseAt)
                .build();

        FeedbackResponse response = mapper.toResponse(feedback);

        assertEquals(1L, response.id());
        assertEquals(2L, response.customerProfileId());
        assertEquals(3L, response.conversationId());
        assertEquals("CONVERSATION", response.type());
        assertEquals("WEBCHAT", response.source());
        assertEquals(5, response.rating());
        assertEquals("Helpful", response.comment());
        assertEquals("quality", response.category());
        assertEquals(false, response.isAnonymous());
        assertEquals(submittedAt, response.submittedAt());
        assertEquals(readAt, response.reviewedAt());
        assertEquals("admin", response.reviewedBy());
        assertEquals("RESPONDED", response.status());
        assertEquals("Thank you", response.adminResponse());
        assertEquals(responseAt, response.responseAt());
    }

    @Test
    void mapsNullEnumsAsNull() {
        FeedbackResponse response = mapper.toResponse(new Feedback());

        assertNull(response.type());
        assertNull(response.source());
        assertNull(response.status());
        assertNull(mapper.toResponse(null));
    }
}
