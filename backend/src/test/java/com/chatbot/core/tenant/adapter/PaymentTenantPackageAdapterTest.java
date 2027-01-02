package com.chatbot.core.tenant.adapter;

import com.chatbot.core.payment.plan.model.Package;
import com.chatbot.core.tenant.service.TenantPackageService;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PaymentTenantPackageAdapterTest {

    @Test
    void delegatesPackageUpgradeAndMapsCurrentPackageId() {
        TenantPackageService tenantPackageService = mock(TenantPackageService.class);
        PaymentTenantPackageAdapter adapter = new PaymentTenantPackageAdapter(tenantPackageService);
        Package currentPackage = mock(Package.class);
        when(tenantPackageService.getCurrentTenantPackage(9L)).thenReturn(currentPackage);
        when(currentPackage.getPackageId()).thenReturn("pro");

        adapter.upgradeTenantPackage(9L, "pro");

        assertEquals("pro", adapter.getCurrentPackageId(9L));
        verify(tenantPackageService).upgradeTenantPackage(9L, "pro");
        verify(tenantPackageService).getCurrentTenantPackage(9L);
    }
}
