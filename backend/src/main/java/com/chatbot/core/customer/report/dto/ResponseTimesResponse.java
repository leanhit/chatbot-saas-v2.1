package com.chatbot.core.customer.report.dto;

public record ResponseTimesResponse(
        Double avgFirstAgentResponseSeconds,
        Double avgFirstBotResponseSeconds,
        Double avgResolutionSeconds,
        long resolvedCount
) {}
