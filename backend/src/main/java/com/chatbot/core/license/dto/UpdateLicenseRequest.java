package com.chatbot.core.license.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Builder;

import java.time.Instant;
import java.util.List;
import java.util.Map;

@Builder
public record UpdateLicenseRequest(
        String planName,
        Boolean isActive,
        Instant expiresAt,
        List<String> features,
        List<String> modules,
        Map<String, Integer> limits
) {}
