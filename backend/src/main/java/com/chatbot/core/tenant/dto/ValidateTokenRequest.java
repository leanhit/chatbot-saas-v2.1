package com.chatbot.core.tenant.dto;

import jakarta.validation.constraints.NotBlank;

public record ValidateTokenRequest(
        @NotBlank
        String token
) {}
