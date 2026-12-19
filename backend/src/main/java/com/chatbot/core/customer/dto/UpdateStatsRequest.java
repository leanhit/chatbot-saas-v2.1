package com.chatbot.core.customer.dto;

import jakarta.validation.constraints.Min;

public record UpdateStatsRequest(
        @Min(0)
        Integer messageCount,
        @Min(0)
        Integer responseTimeSeconds
) {}
