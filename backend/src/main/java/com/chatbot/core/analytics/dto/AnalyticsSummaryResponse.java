package com.chatbot.core.analytics.dto;

import lombok.Builder;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Map;

@Builder
public record AnalyticsSummaryResponse(
    Long id,
    LocalDate summaryDate,
    Integer totalConversations,
    Integer newConversations,
    Integer closedConversations,
    Integer totalMessages,
    Integer userMessages,
    Integer botMessages,
    Integer agentMessages,
    Integer escalationsCount,
    Double avgFirstResponseMinutes,
    Double avgResolutionMinutes,
    Double avgSentimentScore,
    Integer negativeSentimentCount,
    Integer aiSuggestionsCount,
    Integer aiSuggestionsAccepted,
    Integer aiSuggestionsRejected,
    Map<String, Object> metrics,
    LocalDateTime createdAt
) {
}
