package com.chatbot.core.tenant.adapter;

import com.chatbot.core.payment.plan.model.Package;
import com.chatbot.core.tenant.service.TenantPackageService;
import com.chatbot.core.user.port.UserTenantPackagePort;
import com.chatbot.core.user.port.UserTenantPackagePort.PackageSummary;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class UserTenantPackageAdapter implements UserTenantPackagePort {

    private final TenantPackageService tenantPackageService;

    @Override
    public Long resolveTenantIdByUserEmail(String userEmail) {
        return tenantPackageService.extractTenantIdWithFallback(null, userEmail);
    }

    @Override
    public PackageSummary getCurrentTenantPackage(Long tenantId) {
        Package currentPackage = tenantPackageService.getCurrentTenantPackage(tenantId);
        if (currentPackage == null) {
            return null;
        }
        return new PackageSummary(
                currentPackage.getPackageId(),
                currentPackage.getName(),
                currentPackage.getPrice(),
                currentPackage.getMessageLimit(),
                currentPackage.getChatbotLimit(),
                currentPackage.getHasPrioritySupport(),
                currentPackage.getHasAnalytics(),
                currentPackage.getHasAdvancedAnalytics(),
                currentPackage.getHasCustomIntegrations(),
                currentPackage.getHasDedicatedSupport(),
                currentPackage.getHasCustomFeatures(),
                currentPackage.getHasSlaGuarantee());
    }
}
