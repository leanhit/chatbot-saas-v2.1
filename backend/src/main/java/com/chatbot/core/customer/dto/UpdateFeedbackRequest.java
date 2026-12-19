package com.chatbot.core.customer.dto;

public record UpdateFeedbackRequest(
        String status,
        String adminResponse
) {}
