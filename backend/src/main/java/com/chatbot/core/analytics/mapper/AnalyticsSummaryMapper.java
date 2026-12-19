package com.chatbot.core.analytics.mapper;

import com.chatbot.core.analytics.dto.AnalyticsSummaryResponse;
import com.chatbot.core.analytics.model.AnalyticsDailySummary;
import org.springframework.stereotype.Component;

/**
 * Mapping AnalyticsDailySummary → AnalyticsSummaryResponse.
 */
@Component
public class AnalyticsSummaryMapper {

    public AnalyticsSummaryResponse toResponse(AnalyticsDailySummary s) {
        if (s == null) return null;
        return AnalyticsSummaryResponse.builder()
            .id(s.getId())
            .summaryDate(s.getSummaryDate())
            .totalConversations(s.getTotalConversations())
            .newConversations(s.getNewConversations())
            .closedConversations(s.getClosedConversations())
            .totalMessages(s.getTotalMessages())
            .userMessages(s.getUserMessages())
            .botMessages(s.getBotMessages())
            .agentMessages(s.getAgentMessages())
            .escalationsCount(s.getEscalationsCount())
            .avgFirstResponseMinutes(s.getAvgFirstResponseMinutes())
            .avgResolutionMinutes(s.getAvgResolutionMinutes())
            .avgSentimentScore(s.getAvgSentimentScore())
            .negativeSentimentCount(s.getNegativeSentimentCount())
            .aiSuggestionsCount(s.getAiSuggestionsCount())
            .aiSuggestionsAccepted(s.getAiSuggestionsAccepted())
            .aiSuggestionsRejected(s.getAiSuggestionsRejected())
            .metrics(s.getMetrics())
            .createdAt(s.getCreatedAt())
            .build();
    }
}
