package com.chatbot.core.ai.mapper;

import com.chatbot.core.ai.dto.AiSuggestionResponse;
import com.chatbot.core.ai.dto.SentimentResponse;
import com.chatbot.core.ai.model.AiSuggestion;
import com.chatbot.core.ai.model.AiSuggestionStatus;
import com.chatbot.core.ai.model.ConversationSentiment;
import com.chatbot.core.ai.model.SentimentLabel;
import com.chatbot.core.ai.model.SentimentSource;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class AiMapperTest {

    private final AiMapper mapper = new AiMapper();

    @Test
    void mapsAiSuggestionEnumsAndTimestamps() {
        LocalDateTime respondedAt = LocalDateTime.of(2025, 1, 2, 3, 4, 5);
        LocalDateTime createdAt = LocalDateTime.of(2025, 1, 1, 3, 4, 5);
        AiSuggestion suggestion = AiSuggestion.builder()
                .id(10L)
                .conversationId(20L)
                .agentId(30L)
                .suggestionText("Offer a refund")
                .confidence(0.91)
                .provider("openai")
                .model("gpt-test")
                .status(AiSuggestionStatus.ACCEPTED)
                .responseNote("Accepted")
                .respondedAt(respondedAt)
                .build();
        suggestion.setCreatedAt(createdAt);

        AiSuggestionResponse response = mapper.toResponse(suggestion);

        assertEquals(10L, response.id());
        assertEquals(20L, response.conversationId());
        assertEquals(30L, response.agentId());
        assertEquals("Offer a refund", response.suggestionText());
        assertEquals(0.91, response.confidence());
        assertEquals("openai", response.provider());
        assertEquals("gpt-test", response.model());
        assertEquals("ACCEPTED", response.status());
        assertEquals("Accepted", response.responseNote());
        assertEquals(respondedAt, response.respondedAt());
        assertEquals(createdAt, response.createdAt());
        assertNull(mapper.toResponse((AiSuggestion) null));
    }

    @Test
    void mapsSentimentEnumsAndNullDefaults() {
        LocalDateTime createdAt = LocalDateTime.of(2025, 2, 3, 4, 5, 6);
        ConversationSentiment sentiment = ConversationSentiment.builder()
                .id(40L)
                .conversationId(50L)
                .messageId(60L)
                .score(-0.75)
                .label(SentimentLabel.NEGATIVE)
                .source(SentimentSource.LEXICON)
                .build();
        sentiment.setCreatedAt(createdAt);

        SentimentResponse response = mapper.toResponse(sentiment);

        assertEquals(40L, response.id());
        assertEquals(50L, response.conversationId());
        assertEquals(60L, response.messageId());
        assertEquals(-0.75, response.score());
        assertEquals("NEGATIVE", response.label());
        assertEquals("LEXICON", response.source());
        assertEquals(createdAt, response.createdAt());
        assertNull(mapper.toResponse((ConversationSentiment) null));
    }
}
