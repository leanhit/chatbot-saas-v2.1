package com.chatbot.core.tenant.adapter;

import com.chatbot.core.payment.plan.port.PaymentTenantPackagePort;
import com.chatbot.core.tenant.service.TenantPackageService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class PaymentTenantPackageAdapter implements PaymentTenantPackagePort {

    private final TenantPackageService tenantPackageService;

    @Override
    public void upgradeTenantPackage(Long tenantId, String packageId) {
        tenantPackageService.upgradeTenantPackage(tenantId, packageId);
    }

    @Override
    public String getCurrentPackageId(Long tenantId) {
        return tenantPackageService.getCurrentTenantPackage(tenantId).getPackageId();
    }
}
