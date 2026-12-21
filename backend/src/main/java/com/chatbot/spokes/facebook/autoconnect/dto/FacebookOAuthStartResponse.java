package com.chatbot.spokes.facebook.autoconnect.dto;

public record FacebookOAuthStartResponse(
        String authorizationUrl,
        long stateExpiresInSeconds) {}
