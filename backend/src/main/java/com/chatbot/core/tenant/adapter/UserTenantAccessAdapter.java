package com.chatbot.core.tenant.adapter;

import com.chatbot.core.tenant.guard.TenantPermissionValidator;
import com.chatbot.core.user.model.User;
import com.chatbot.core.user.port.UserTenantAccessPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class UserTenantAccessAdapter implements UserTenantAccessPort {

    private final TenantPermissionValidator tenantPermissionValidator;

    @Override
    public String getCurrentUserEmail() {
        return tenantPermissionValidator.getCurrentUserEmail();
    }

    @Override
    public User getCurrentUser() {
        return tenantPermissionValidator.getCurrentUser();
    }

    @Override
    public boolean isSystemAdmin(String userEmail) {
        return tenantPermissionValidator.isAdmin(userEmail);
    }

    @Override
    public boolean isTenantAdmin(Long tenantId, String userEmail) {
        return tenantPermissionValidator.isTenantAdmin(tenantId, userEmail);
    }

    @Override
    public boolean isTenantOwner(Long tenantId, String userEmail) {
        return tenantPermissionValidator.isOwner(tenantId, userEmail);
    }
}
