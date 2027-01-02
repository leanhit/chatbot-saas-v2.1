package com.chatbot.core.tenant.adapter;

import com.chatbot.core.customer.port.CustomerAuditPort;
import com.chatbot.core.tenant.service.TenantAuditLogService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class CustomerAuditAdapter implements CustomerAuditPort {

    private final TenantAuditLogService auditLogService;

    @Override
    public void logActionAsync(Long tenantId, String userEmail, String action, String details) {
        auditLogService.logActionAsync(tenantId, userEmail, action, details);
    }
}
