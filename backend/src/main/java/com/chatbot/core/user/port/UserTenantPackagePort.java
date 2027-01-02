package com.chatbot.core.user.port;

import java.math.BigDecimal;

public interface UserTenantPackagePort {

    Long resolveTenantIdByUserEmail(String userEmail);

    PackageSummary getCurrentTenantPackage(Long tenantId);

    record PackageSummary(
            String packageId,
            String name,
            BigDecimal price,
            Integer messageLimit,
            Integer chatbotLimit,
            Boolean hasPrioritySupport,
            Boolean hasAnalytics,
            Boolean hasAdvancedAnalytics,
            Boolean hasCustomIntegrations,
            Boolean hasDedicatedSupport,
            Boolean hasCustomFeatures,
            Boolean hasSlaGuarantee) {}
}
