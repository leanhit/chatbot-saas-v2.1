package com.chatbot.spokes.facebook.autoconnect.dto;

public record ConnectionError(
        String pageName,
        String errorMessage
) {}
