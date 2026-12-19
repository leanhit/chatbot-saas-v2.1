package com.chatbot.core.ai.mapper;

import com.chatbot.core.ai.dto.AiSuggestionResponse;
import com.chatbot.core.ai.dto.SentimentResponse;
import com.chatbot.core.ai.model.AiSuggestion;
import com.chatbot.core.ai.model.ConversationSentiment;
import org.springframework.stereotype.Component;

/**
 * Mapping AI entities → response DTOs.
 */
@Component
public class AiMapper {

    public AiSuggestionResponse toResponse(AiSuggestion s) {
        if (s == null) return null;
        return AiSuggestionResponse.builder()
            .id(s.getId())
            .conversationId(s.getConversationId())
            .agentId(s.getAgentId())
            .suggestionText(s.getSuggestionText())
            .confidence(s.getConfidence())
            .provider(s.getProvider())
            .model(s.getModel())
            .status(s.getStatus() != null ? s.getStatus().name() : null)
            .responseNote(s.getResponseNote())
            .respondedAt(s.getRespondedAt())
            .createdAt(s.getCreatedAt())
            .build();
    }

    public SentimentResponse toResponse(ConversationSentiment s) {
        if (s == null) return null;
        return SentimentResponse.builder()
            .id(s.getId())
            .conversationId(s.getConversationId())
            .messageId(s.getMessageId())
            .score(s.getScore())
            .label(s.getLabel() != null ? s.getLabel().name() : null)
            .source(s.getSource() != null ? s.getSource().name() : null)
            .createdAt(s.getCreatedAt())
            .build();
    }
}
