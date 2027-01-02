package com.chatbot.core.tenant.profile.mapper;

import com.chatbot.core.tenant.profile.dto.TenantProfileResponse;
import com.chatbot.core.tenant.profile.model.TenantProfile;
import org.springframework.stereotype.Component;

@Component
public class TenantProfileMapper {

    public TenantProfileResponse toResponse(TenantProfile profile) {
        if (profile == null) {
            return null;
        }
        String logoUrl = profile.getLogoUrl();
        return TenantProfileResponse.builder()
                .tenantId(profile.getId())
                .description(profile.getDescription())
                .industry(profile.getIndustry())
                .plan(profile.getPlan())
                .companySize(profile.getCompanySize())
                .legalName(profile.getLegalName())
                .taxCode(profile.getTaxCode())
                .contactEmail(profile.getContactEmail())
                .contactPhone(profile.getContactPhone())
                .logoUrl(logoUrl)
                .faviconUrl(profile.getFaviconUrl())
                .primaryColor(profile.getPrimaryColor())
                .build();
    }
}
