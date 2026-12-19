package com.chatbot.core.message.store.dto;

import java.util.List;

/**
 * DTO for Agent Conversation Statistics (record).
 * Contains KPI metrics and chart data for individual agent performance.
 */
public record AgentConversationStatsResponse(
        Long agentId,
        String agentName,
        String period,
        Long totalConversations,
        Long resolvedCount,
        Long unresolvedCount,
        Long pendingCount,
        Double resolutionRate,
        Double avgFirstResponseSeconds,
        Double csatScore,
        Long slaBreachCount,
        Integer activeConversations,
        List<DailyStatPoint> dailyStats
) {
    public record DailyStatPoint(
            String date,
            Long total,
            Long resolved
    ) {}
}
