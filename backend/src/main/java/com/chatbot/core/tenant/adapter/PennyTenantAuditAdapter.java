package com.chatbot.core.tenant.adapter;

import com.chatbot.core.penny.port.PennyTenantAuditPort;
import com.chatbot.core.tenant.service.TenantAuditLogService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class PennyTenantAuditAdapter implements PennyTenantAuditPort {

    private final TenantAuditLogService tenantAuditLogService;

    @Override
    public void logActionAsync(Long tenantId, String userEmail, String action, String details) {
        tenantAuditLogService.logActionAsync(tenantId, userEmail, action, details);
    }
}
