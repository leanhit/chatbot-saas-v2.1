package com.chatbot.core.tenant.mapper;

import com.chatbot.core.tenant.dto.TenantAuditLogResponse;
import com.chatbot.core.tenant.model.TenantAuditLog;
import com.chatbot.shared.utils.DateUtils;
import org.springframework.stereotype.Component;

/**
 * Mapping TenantAuditLog → TenantAuditLogResponse.
 */
@Component
public class TenantAuditLogMapper {

    public TenantAuditLogResponse toResponse(TenantAuditLog l) {
        if (l == null) return null;
        return TenantAuditLogResponse.builder()
                .id(l.getId())
                .tenantId(l.getTenantId())
                .userEmail(l.getUserEmail())
                .action(l.getAction())
                .details(l.getDetails())
                .createdAt(DateUtils.toInstant(l.getCreatedAt()))
                .build();
    }
}
