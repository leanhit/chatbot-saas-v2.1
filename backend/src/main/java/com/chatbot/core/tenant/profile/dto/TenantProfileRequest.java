package com.chatbot.core.tenant.profile.dto;

import jakarta.validation.constraints.Size;
import lombok.Builder;

@Builder
public record TenantProfileRequest(
        @Size(max = 1000)
        String description,
        @Size(max = 100)
        String industry,
        @Size(max = 50)
        String plan,
        @Size(max = 50)
        String companySize,
        @Size(max = 255)
        String legalName,
        @Size(max = 255)
        String taxCode,
        @Size(max = 255)
        String contactEmail,
        @Size(max = 255)
        String contactPhone,
        @Size(max = 255)
        String logoUrl,
        @Size(max = 255)
        String faviconUrl,
        @Size(max = 50)
        String primaryColor
) {}
