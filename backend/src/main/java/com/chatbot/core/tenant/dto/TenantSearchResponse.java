package com.chatbot.core.tenant.dto;

import lombok.Builder;
import com.chatbot.core.tenant.model.TenantStatus;
import com.chatbot.core.tenant.model.TenantVisibility;
import com.chatbot.shared.utils.DateUtils;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonIgnore;
import java.time.Instant;

@Builder
public record TenantSearchResponse(
        Long id,
        String tenantKey,
        String name,
        TenantStatus status,
        TenantVisibility visibility,
        Instant createdAt,
        TenantMembershipStatus membershipStatus,
        String logoUrl,
        String contactEmail,
        String province
) {}
