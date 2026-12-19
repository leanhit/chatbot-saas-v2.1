package com.chatbot.core.customer.report.dto;

public record AgentWorkloadItem(
        Long agentId,
        String agentName,
        long totalConversations,
        long resolvedCount,
        double resolutionRate,
        Double avgFirstResponseSeconds,
        long openCount
) {}
