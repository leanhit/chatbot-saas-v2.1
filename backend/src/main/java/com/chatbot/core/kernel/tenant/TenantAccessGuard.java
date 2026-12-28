package com.chatbot.core.kernel.tenant;

import com.chatbot.core.kernel.tenant.exception.InsufficientPermissionException;
import com.chatbot.core.tenant.service.TenantAuditLogService;
import com.chatbot.core.kernel.tenant.TenantPermissionValidator;
import com.chatbot.shared.exceptions.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class TenantAccessGuard {

    private final TenantPermissionValidator permissionValidator;
    private final TenantAuditLogService auditLogService;

    public void requireActiveMember(Long tenantId, String userEmail, String action) {
        if (allowSystemAdmin(tenantId, userEmail, action)) {
            return;
        }
        if (!permissionValidator.isActiveMember(tenantId, userEmail)) {
            throw denied();
        }
    }

    public void requireOwnerOrEditor(Long tenantId, String userEmail, String action) {
        if (allowSystemAdmin(tenantId, userEmail, action)) {
            return;
        }
        if (!permissionValidator.isOwnerOrEditor(tenantId, userEmail)) {
            throw denied();
        }
    }

    public void requireOwner(Long tenantId, String userEmail, String action) {
        if (allowSystemAdmin(tenantId, userEmail, action)) {
            return;
        }
        if (!permissionValidator.isOwner(tenantId, userEmail)) {
            throw denied();
        }
    }

    public boolean allowAdminBreakGlass(Long tenantId, String userEmail, String action) {
        return allowSystemAdmin(tenantId, userEmail, action);
    }

    public boolean allowOwnerOrAdminBreakGlass(Long tenantId, String userEmail, String action) {
        if (tenantId == null || userEmail == null || userEmail.isBlank()) {
            return false;
        }
        return permissionValidator.isOwner(tenantId, userEmail)
                || allowSystemAdmin(tenantId, userEmail, action);
    }

    private boolean allowSystemAdmin(Long tenantId, String userEmail, String action) {
        if (tenantId == null || userEmail == null || userEmail.isBlank()) {
            return false;
        }
        if (!permissionValidator.isAdmin(userEmail)) {
            return false;
        }
        auditLogService.logAction(tenantId, userEmail, "ADMIN_BREAK_GLASS_TENANT_ACCESS", action);
        return true;
    }

    private InsufficientPermissionException denied() {
        return new InsufficientPermissionException(
                ErrorCode.CANNOT_ACCESS_TENANT,
                "You do not have permission to access this tenant");
    }
}
