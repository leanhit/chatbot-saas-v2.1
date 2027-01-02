package com.chatbot.core.kernel.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.cors.CorsConfiguration;

import java.util.Arrays;
import java.util.List;

@Component
public class WebSocketOriginPolicy {

    private final List<String> allowedPatterns;

    public WebSocketOriginPolicy(
            @Value("${websocket.allowed-origin-patterns:http://localhost:3003,http://localhost:8080}")
            String configuredPatterns) {
        this.allowedPatterns = Arrays.stream(configuredPatterns.split(","))
                .map(String::trim)
                .filter(pattern -> !pattern.isEmpty())
                .toList();
        if (allowedPatterns.isEmpty() || allowedPatterns.stream().anyMatch(pattern ->
                pattern.contains("*")
                        && !pattern.matches("^https?://\\*\\.[A-Za-z0-9.-]+(?::[0-9]{1,5})?$"))) {
            throw new IllegalStateException("WebSocket origins must be explicitly configured");
        }
    }

    public String[] allowedPatterns() {
        return allowedPatterns.toArray(String[]::new);
    }

    public boolean allows(String origin) {
        if (origin == null || origin.isBlank()) {
            return false;
        }
        CorsConfiguration configuration = new CorsConfiguration();
        configuration.setAllowedOriginPatterns(allowedPatterns);
        configuration.setAllowCredentials(true);
        return configuration.checkOrigin(origin) != null;
    }
}
