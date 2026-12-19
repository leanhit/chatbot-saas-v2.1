package com.chatbot.core.customer.dto;

public record ImportRowError(int row, String column, String message) {}
