package com.chatbot.core.tenant.adapter;

import com.chatbot.core.payment.common.port.PaymentTenantAccessPort;
import com.chatbot.core.tenant.guard.TenantPermissionValidator;
import com.chatbot.core.tenant.guard.TenantSecurityEvaluator;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component("paymentTenantAccess")
@RequiredArgsConstructor
public class PaymentTenantAccessAdapter implements PaymentTenantAccessPort {

    private final TenantPermissionValidator permissionValidator;
    private final TenantSecurityEvaluator securityEvaluator;

    @Override
    public boolean isOwner(Long tenantId, String userEmail) {
        return permissionValidator.isOwner(tenantId, userEmail);
    }

    @Override
    public boolean isCurrentUserTenantOwner(Long tenantId) {
        return securityEvaluator.isTenantOwner(tenantId);
    }
}
