package com.chatbot.core.customer.report.dto;

import java.time.LocalDate;
import java.util.Map;

public record CrmOverviewResponse(
        LocalDate from,
        LocalDate to,
        long totalConversations,
        Map<String, Long> byChannel,
        Map<String, Long> byStatus,
        Map<String, Long> byResolutionStatus
) {}
