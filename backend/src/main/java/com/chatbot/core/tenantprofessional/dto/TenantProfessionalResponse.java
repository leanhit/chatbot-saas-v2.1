package com.chatbot.core.tenantprofessional.dto;

import lombok.Builder;
import java.time.Instant;

@Builder
public record TenantProfessionalResponse(
        Long id,
        Long tenantId,
        String jobTitle,
        String department,
        String company,
        String linkedinUrl,
        String website,
        String location,
        String skills,
        String experience,
        String education,
        String certifications,
        String languages,
        String availability,
        String hourlyRate,
        String portfolioUrl,
        Instant createdAt,
        Instant updatedAt
) {}
