package com.chatbot.core.training.controller;

import java.net.URI;

/**
 * Shared validation helper for user-supplied training URLs rendered as links.
 * Allows blank values, root-relative paths ("/..."), and http/https URLs only.
 */
final class TrainingUrlValidator {

    private TrainingUrlValidator() {
    }

    static String validateOptionalUrl(String rawUrl, String fieldName) {
        if (rawUrl == null || rawUrl.isBlank()) {
            return rawUrl;
        }
        String trimmed = rawUrl.trim();
        if (trimmed.startsWith("/") && !trimmed.startsWith("//")) {
            return trimmed;
        }
        URI uri;
        try {
            uri = URI.create(trimmed);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Invalid URL for " + fieldName, e);
        }
        String scheme = uri.getScheme();
        if (scheme == null || (!"http".equalsIgnoreCase(scheme) && !"https".equalsIgnoreCase(scheme))) {
            throw new IllegalArgumentException("Only http and https URLs are allowed for " + fieldName);
        }
        if (uri.getHost() == null || uri.getHost().isBlank()) {
            throw new IllegalArgumentException("URL host is required for " + fieldName);
        }
        return trimmed;
    }
}
