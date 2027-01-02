package com.chatbot.core.tenant.professional.dto;

import lombok.Builder;
import jakarta.validation.constraints.Size;

@Builder
public record TenantProfessionalRequest(
        @Size(max = 255)
        String jobTitle,
        @Size(max = 255)
        String department,
        @Size(max = 200)
        String company,
        @Size(max = 255)
        String linkedinUrl,
        @Size(max = 255)
        String website,
        @Size(max = 255)
        String location,
        String skills,
        String experience,
        String education,
        String certifications,
        @Size(max = 255)
        String languages,
        @Size(max = 255)
        String availability,
        @Size(max = 100)
        String hourlyRate,
        @Size(max = 255)
        String portfolioUrl
) {}
