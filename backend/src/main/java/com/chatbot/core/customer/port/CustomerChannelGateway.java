package com.chatbot.core.customer.port;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.Optional;

public interface CustomerChannelGateway {
    Page<ChannelCustomerProfile> findCustomers(Long tenantId, Pageable pageable);

    Optional<ChannelCustomerProfile> findCustomerByExternalId(Long tenantId, String externalId);

    Page<ChannelCustomerProfile> searchCustomers(Long tenantId, String keyword, Pageable pageable);

    Page<ChannelCustomerProfile> findUnmappedCustomers(Long tenantId, Pageable pageable);

    long countCustomers(Long tenantId);
}
