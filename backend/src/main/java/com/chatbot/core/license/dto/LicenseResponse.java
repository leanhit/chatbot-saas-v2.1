package com.chatbot.core.license.dto;

import com.chatbot.shared.utils.DateUtils;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Builder;

import java.time.Instant;
import java.util.List;
import java.util.Map;

@Builder
public record LicenseResponse(
        Long id,
        String planName,
        Boolean isActive,
        @JsonFormat(pattern = DateUtils.API_DATETIME_FORMAT, timezone = DateUtils.API_TIMEZONE)
        Instant expiresAt,
        List<String> features,
        List<String> modules,
        Map<String, Integer> limits,
        @JsonFormat(pattern = DateUtils.API_DATETIME_FORMAT, timezone = DateUtils.API_TIMEZONE)
        Instant createdAt,
        @JsonFormat(pattern = DateUtils.API_DATETIME_FORMAT, timezone = DateUtils.API_TIMEZONE)
        Instant updatedAt,
        Long exp,
        String sub,
        String email,
        Integer schemaVersion,
        String licenseId,
        String token
) {
    public LicenseResponse withToken(String newToken) {
        return new LicenseResponse(id, planName, isActive, expiresAt, features, modules,
                limits, createdAt, updatedAt, exp, sub, email, schemaVersion, licenseId, newToken);
    }
}
