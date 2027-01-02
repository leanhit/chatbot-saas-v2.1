package com.chatbot.core.tenant.adapter;

import com.chatbot.core.address.port.TenantAddressAccessPort;
import com.chatbot.core.tenant.guard.TenantAccessGuard;
import com.chatbot.core.tenant.guard.TenantPermissionValidator;
import com.chatbot.core.tenant.repository.TenantRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
@RequiredArgsConstructor
public class TenantAddressAccessAdapter implements TenantAddressAccessPort {

    private final TenantRepository tenantRepository;
    private final TenantPermissionValidator permissionValidator;
    private final TenantAccessGuard tenantAccessGuard;

    @Override
    public Optional<Long> findTenantIdByKey(String tenantKey) {
        return tenantRepository.findByTenantKey(tenantKey).map(tenant -> tenant.getId());
    }

    @Override
    public Long getCurrentUserId() {
        return permissionValidator.getCurrentUser().getId();
    }

    @Override
    public void requireTenantRead(Long tenantId) {
        tenantAccessGuard.requireActiveMember(
                tenantId, permissionValidator.getCurrentUserEmail(), "ADDRESS_READ");
    }

    @Override
    public void requireTenantWrite(Long tenantId) {
        tenantAccessGuard.requireOwnerOrEditor(
                tenantId, permissionValidator.getCurrentUserEmail(), "ADDRESS_WRITE");
    }
}
