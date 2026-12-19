package com.chatbot.core.tenant.dto;

import lombok.Builder;
import com.chatbot.core.tenant.model.TenantAuditLog;
import com.chatbot.shared.utils.DateUtils;
import com.fasterxml.jackson.annotation.JsonFormat;
import java.time.Instant;

@Builder
public record TenantAuditLogResponse(
        Long id,
        Long tenantId,
        String userEmail,
        String action,
        String details,
        Instant createdAt
) {}
