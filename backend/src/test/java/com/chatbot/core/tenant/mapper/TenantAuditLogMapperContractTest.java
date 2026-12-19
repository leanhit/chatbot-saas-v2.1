package com.chatbot.core.tenant.mapper;

import com.chatbot.core.tenant.dto.TenantAuditLogResponse;
import com.chatbot.core.tenant.model.TenantAuditLog;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class TenantAuditLogMapperContractTest {

    private final TenantAuditLogMapper mapper = new TenantAuditLogMapper();

    @Test
    void mapsAuditFieldsAndUtcTimestamp() {
        LocalDateTime createdAt = LocalDateTime.of(2026, 12, 17, 10, 30);
        TenantAuditLog log = TenantAuditLog.builder()
                .id(10L)
                .tenantId(7L)
                .userEmail("admin@example.test")
                .action("CREATE_TENANT")
                .details("created tenant")
                .build();
        log.setCreatedAt(createdAt);

        TenantAuditLogResponse response = mapper.toResponse(log);

        assertEquals(10L, response.id());
        assertEquals(7L, response.tenantId());
        assertEquals("admin@example.test", response.userEmail());
        assertEquals("CREATE_TENANT", response.action());
        assertEquals("created tenant", response.details());
        assertEquals(Instant.parse("2026-12-17T10:30:00Z"), response.createdAt());
        assertNull(mapper.toResponse(null));
    }
}
