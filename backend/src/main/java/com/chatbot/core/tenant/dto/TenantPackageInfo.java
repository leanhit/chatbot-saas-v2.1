package com.chatbot.core.tenant.dto;

import lombok.Builder;
import com.chatbot.core.payment.plan.model.Package;
import java.time.Instant;

@Builder
public record TenantPackageInfo(
        Long tenantId,
        Package packageInfo,
        Instant packageActivatedAt,
        Instant packageExpiresAt,
        String expiresAtDisplay,
        boolean isExpired,
        boolean isFree
) {}
