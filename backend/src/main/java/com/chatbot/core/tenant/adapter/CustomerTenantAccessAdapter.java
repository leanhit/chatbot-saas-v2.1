package com.chatbot.core.tenant.adapter;

import com.chatbot.core.customer.port.CustomerTenantAccessPort;
import com.chatbot.core.tenant.guard.TenantPermissionValidator;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class CustomerTenantAccessAdapter implements CustomerTenantAccessPort {

    private final TenantPermissionValidator permissionValidator;

    @Override
    public String getCurrentUserEmail() {
        return permissionValidator.getCurrentUserEmail();
    }

    @Override
    public boolean isActiveMember(Long tenantId, String userEmail) {
        return permissionValidator.isActiveMember(tenantId, userEmail);
    }

    @Override
    public boolean isOwnerOrEditor(Long tenantId, String userEmail) {
        return permissionValidator.isOwnerOrEditor(tenantId, userEmail);
    }
}
