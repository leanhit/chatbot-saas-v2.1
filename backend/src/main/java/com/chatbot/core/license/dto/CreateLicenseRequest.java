package com.chatbot.core.license.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Builder;

import java.time.Instant;
import java.util.List;
import java.util.Map;

@Builder
public record CreateLicenseRequest(
        @NotNull(message = "User ID cannot be null")
        Long userId,
        @NotBlank(message = "Plan name cannot be blank")
        String planName,
        Boolean isActive,
        Instant expiresAt,
        List<String> features,
        List<String> modules,
        Map<String, Integer> limits
) {
    public CreateLicenseRequest {
        if (isActive == null) {
            isActive = true;
        }
    }
}
