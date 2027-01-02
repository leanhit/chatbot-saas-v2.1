package com.chatbot.core.penny.port;

import java.util.Optional;

public interface PennyTenantDirectoryPort {

    Optional<String> findTenantKeyById(Long tenantId);

    Optional<Long> findTenantIdByKey(String tenantKey);
}
