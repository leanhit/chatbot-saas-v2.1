package com.chatbot.core.tenant.adapter;

import com.chatbot.core.payment.plan.model.Package;
import com.chatbot.core.tenant.service.TenantPackageService;
import com.chatbot.core.user.port.UserTenantPackagePort.PackageSummary;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.*;

class UserTenantPackageAdapterTest {

    private final TenantPackageService tenantPackageService = mock(TenantPackageService.class);
    private final UserTenantPackageAdapter adapter = new UserTenantPackageAdapter(tenantPackageService);

    @Test
    void mapsPackageEntityToUserOwnedPackageSummary() {
        Package tenantPackage = Package.builder()
                .packageId("pro")
                .name("Pro")
                .price(new BigDecimal("19.99"))
                .messageLimit(1000)
                .chatbotLimit(5)
                .hasPrioritySupport(true)
                .hasAnalytics(true)
                .hasAdvancedAnalytics(false)
                .hasCustomIntegrations(true)
                .hasDedicatedSupport(false)
                .hasCustomFeatures(true)
                .hasSlaGuarantee(false)
                .build();
        when(tenantPackageService.getCurrentTenantPackage(10L)).thenReturn(tenantPackage);

        assertEquals(new PackageSummary(
                "pro", "Pro", new BigDecimal("19.99"), 1000, 5,
                true, true, false, true, false, true, false),
                adapter.getCurrentTenantPackage(10L));
    }

    @Test
    void preservesMissingPackageAsNull() {
        when(tenantPackageService.getCurrentTenantPackage(10L)).thenReturn(null);

        assertNull(adapter.getCurrentTenantPackage(10L));
    }
}
