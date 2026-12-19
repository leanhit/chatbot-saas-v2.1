package com.chatbot.core.message.store.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record ConversationStatisticsResponse(
        Long totalConversations,
        Long activeTakeovers,
        Long pendingMessages,
        Long todayMessages,
        Double growthRate,
        Long activeUsers,
        Double userGrowth,
        Long botResponses,
        Double responseRate,
        Long activeConnections,
        Long averageResponseTime,
        Long totalMessages,
        Double satisfactionRate
) {}
