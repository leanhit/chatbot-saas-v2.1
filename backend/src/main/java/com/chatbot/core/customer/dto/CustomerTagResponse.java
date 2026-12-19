package com.chatbot.core.customer.dto;

public record CustomerTagResponse(
        Long id,
        String name,
        String color,
        String description,
        boolean isActive
) {}
