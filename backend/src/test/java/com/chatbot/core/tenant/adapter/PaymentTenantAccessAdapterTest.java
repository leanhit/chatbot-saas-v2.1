package com.chatbot.core.tenant.adapter;

import com.chatbot.core.tenant.guard.TenantPermissionValidator;
import com.chatbot.core.tenant.guard.TenantSecurityEvaluator;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PaymentTenantAccessAdapterTest {

    @Test
    void delegatesOwnerChecksToTenantAuthorization() {
        TenantPermissionValidator permissionValidator = mock(TenantPermissionValidator.class);
        TenantSecurityEvaluator securityEvaluator = mock(TenantSecurityEvaluator.class);
        PaymentTenantAccessAdapter adapter =
            new PaymentTenantAccessAdapter(permissionValidator, securityEvaluator);
        when(permissionValidator.isOwner(9L, "owner@example.test")).thenReturn(true);
        when(securityEvaluator.isTenantOwner(9L)).thenReturn(true);

        assertTrue(adapter.isOwner(9L, "owner@example.test"));
        assertTrue(adapter.isCurrentUserTenantOwner(9L));

        verify(permissionValidator).isOwner(9L, "owner@example.test");
        verify(securityEvaluator).isTenantOwner(9L);
    }
}
