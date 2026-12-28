package com.chatbot.core.tenant.dto;

import lombok.Builder;
import com.chatbot.core.tenant.model.TenantStatus;
import com.chatbot.core.tenant.model.TenantVisibility;
import com.chatbot.core.tenant.profile.dto.TenantProfileResponse;
import com.chatbot.core.address.dto.AddressDetailResponse;
import java.time.Instant;

@Builder
public record TenantDetailResponse(
        Long id,
        String tenantKey,
        String name,
        TenantStatus status,
        TenantVisibility visibility,
        Instant expiresAt,
        Instant createdAt,
        TenantProfileResponse profile,
        AddressDetailResponse address,
        String currentPackageId,
        String currentPackageName,
        Instant packageActivatedAt
) {}
