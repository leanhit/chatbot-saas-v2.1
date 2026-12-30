package com.chatbot.spokes.facebook.autoconnect.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * Request DTO for listing Facebook pages of a user.
 * Token travels in POST body (HTTPS) — never in URL query string.
 */
public record FacebookPagesRequest(
        @NotBlank(message = "User access token is required")
        String userAccessToken
) {}
