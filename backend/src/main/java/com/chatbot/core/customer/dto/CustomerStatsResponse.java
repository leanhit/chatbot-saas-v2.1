package com.chatbot.core.customer.dto;

/**
 * Customer stats response DTO (record).
 */
public record CustomerStatsResponse(
        long totalCustomers,
        long pendingCustomers,
        long completedCustomers,
        long totalCapturedPhones
) {}
