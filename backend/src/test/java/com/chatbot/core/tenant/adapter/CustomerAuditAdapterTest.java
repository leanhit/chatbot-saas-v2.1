package com.chatbot.core.tenant.adapter;

import com.chatbot.core.tenant.service.TenantAuditLogService;
import org.junit.jupiter.api.Test;

import static org.mockito.Mockito.*;

class CustomerAuditAdapterTest {

    private final TenantAuditLogService auditLogService = mock(TenantAuditLogService.class);
    private final CustomerAuditAdapter adapter = new CustomerAuditAdapter(auditLogService);

    @Test
    void delegatesAsynchronousAuditLogging() {
        adapter.logActionAsync(7L, "member@example.com", "CUSTOMER_IMPORT", "imported=1");

        verify(auditLogService).logActionAsync(7L, "member@example.com", "CUSTOMER_IMPORT", "imported=1");
    }
}
