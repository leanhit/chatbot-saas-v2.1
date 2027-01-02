package com.chatbot.core.tenant.adapter;

import com.chatbot.core.penny.port.PennyTenantAccessPort;
import com.chatbot.core.tenant.guard.TenantAccessGuard;
import com.chatbot.core.tenant.guard.TenantPermissionValidator;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class PennyTenantAccessAdapter implements PennyTenantAccessPort {

    private final TenantPermissionValidator permissionValidator;
    private final TenantAccessGuard tenantAccessGuard;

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

    @Override
    public boolean allowAdminBreakGlass(Long tenantId, String userEmail, String action) {
        return tenantAccessGuard.allowAdminBreakGlass(tenantId, userEmail, action);
    }
}
