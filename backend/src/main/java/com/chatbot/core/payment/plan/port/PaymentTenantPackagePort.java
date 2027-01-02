package com.chatbot.core.payment.plan.port;

public interface PaymentTenantPackagePort {

    void upgradeTenantPackage(Long tenantId, String packageId);

    String getCurrentPackageId(Long tenantId);
}
