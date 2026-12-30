package com.chatbot.core.tenantprofile.dto;

import lombok.Builder;

@Builder
public record TenantProfileResponse(
        Long tenantId,
        String description,
        String industry,
        String plan,
        String companySize,
        String legalName,
        String taxCode,
        String contactEmail,
        String contactPhone,
        String website,
        String logoUrl,
        String faviconUrl,
        String primaryColor
) {}
