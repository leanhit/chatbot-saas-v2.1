package com.chatbot.core.tenant.dto;

import lombok.Builder;
import com.chatbot.shared.utils.DateUtils;
import com.fasterxml.jackson.annotation.JsonFormat;
import java.math.BigDecimal;
import java.time.Instant;

@Builder
public record TenantPackageDetailResponse(
        Long tenantId,
        String tenantKey,
        String currentPackageId,
        Instant packageActivatedAt,
        Instant expiresAt,
        String packageName,
        BigDecimal packagePrice,
        String packageCurrency,
        String packageDuration,
        Integer chatbotLimit,
        Integer messageLimit,
        Integer channelLimit
) {}
