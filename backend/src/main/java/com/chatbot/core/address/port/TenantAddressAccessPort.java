package com.chatbot.core.address.port;

import java.util.Optional;

public interface TenantAddressAccessPort {

    Optional<Long> findTenantIdByKey(String tenantKey);

    Long getCurrentUserId();

    void requireTenantRead(Long tenantId);

    void requireTenantWrite(Long tenantId);
}
