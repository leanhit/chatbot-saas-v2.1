package com.chatbot.core.customer.report.dto;

import java.util.Map;

public record LeadConversionResponse(
        long totalCustomers,
        Map<String, Long> byStage,
        double wonRate,
        double qualifiedRate
) {}
