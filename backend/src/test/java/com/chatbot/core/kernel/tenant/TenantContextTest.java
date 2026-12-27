package com.chatbot.core.kernel.tenant;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class TenantContextTest {

    @AfterEach
    void clearContext() {
        TenantContext.clear();
    }

    @Test
    void executeWithTenantTemporarilyClearsTenantIdAndRestoresBothValues() {
        TenantContext.setCurrentTenant("original-key");
        TenantContext.setTenantId(1L);

        TenantContext.executeWithTenant("scoped-key", () -> {
            assertEquals("scoped-key", TenantContext.getCurrentTenant());
            assertNull(TenantContext.getTenantId());
            return null;
        });

        assertEquals("original-key", TenantContext.getCurrentTenant());
        assertEquals(1L, TenantContext.getTenantId());
    }

    @Test
    void executeWithTenantIdTemporarilyClearsTenantKeyAndRestoresBothValues() {
        TenantContext.setCurrentTenant("original-key");
        TenantContext.setTenantId(1L);

        TenantContext.executeWithTenantId(2L, () -> {
            assertNull(TenantContext.getCurrentTenant());
            assertEquals(2L, TenantContext.getTenantId());
            return null;
        });

        assertEquals("original-key", TenantContext.getCurrentTenant());
        assertEquals(1L, TenantContext.getTenantId());
    }
}
