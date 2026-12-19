package com.chatbot.core.tenant.dto;

import lombok.Builder;
import com.chatbot.core.payment.plan.model.Package;
import com.chatbot.shared.utils.DateUtils;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonIgnore;
import java.time.Instant;
import java.time.LocalDateTime;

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
