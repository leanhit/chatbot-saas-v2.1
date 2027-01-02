package com.chatbot.core.tenant.adapter;

import com.chatbot.core.penny.port.PennyTenantDirectoryPort;
import com.chatbot.core.tenant.repository.TenantRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
@RequiredArgsConstructor
public class PennyTenantDirectoryAdapter implements PennyTenantDirectoryPort {

    private final TenantRepository tenantRepository;

    @Override
    public Optional<String> findTenantKeyById(Long tenantId) {
        return tenantRepository.findById(tenantId).map(tenant -> tenant.getTenantKey());
    }

    @Override
    public Optional<Long> findTenantIdByKey(String tenantKey) {
        return tenantRepository.findByTenantKey(tenantKey).map(tenant -> tenant.getId());
    }
}
