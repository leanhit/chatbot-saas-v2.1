package com.chatbot.core.tenant.profile.dto;

import lombok.Builder;
import com.fasterxml.jackson.annotation.JsonIgnore;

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
