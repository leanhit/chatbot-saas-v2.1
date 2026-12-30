package com.chatbot.core.customer.service;

import com.chatbot.core.customer.dto.CustomerResponse;
import com.chatbot.core.customer.dto.CustomerStatsResponse;
import com.chatbot.core.customer.mapper.CustomerLegacyMapper;
import com.chatbot.core.kernel.tenant.TenantContext;
import com.chatbot.core.customer.port.CustomerChannelGateway;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class CustomerService {

    private final CustomerChannelGateway customerChannelGateway;
    private final CustomerLegacyMapper customerLegacyMapper;

    @Transactional(value = "appTransactionManager", readOnly = true)
    public Page<CustomerResponse> getCustomers(Pageable pageable) {
        Long tenantId = TenantContext.getTenantId();
        if (tenantId == null) {
            log.warn("No tenant ID found in context when fetching customers");
            return Page.empty(pageable);
        }

        var usersPage = customerChannelGateway.findCustomers(tenantId, pageable);
        return usersPage.map(customerLegacyMapper::toResponse);
    }

    @Transactional(value = "appTransactionManager", readOnly = true)
    public CustomerResponse getCustomerByPsid(String psid) {
        Long tenantId = TenantContext.getTenantId();
        if (tenantId == null) {
            throw new RuntimeException("No tenant ID found in context");
        }

        var user = customerChannelGateway.findCustomerByExternalId(tenantId, psid)
                .orElseThrow(() -> new EntityNotFoundException("Customer not found with PSID: " + psid));

        return customerLegacyMapper.toResponse(user);
    }

    @Transactional(value = "appTransactionManager", readOnly = true)
    public Page<CustomerResponse> searchCustomers(String keyword, Pageable pageable) {
        Long tenantId = TenantContext.getTenantId();
        if (tenantId == null) {
            return Page.empty(pageable);
        }

        if (keyword == null || keyword.trim().isEmpty()) {
            return getCustomers(pageable);
        }

        var usersPage = customerChannelGateway.searchCustomers(tenantId, keyword.trim(), pageable);
        return usersPage.map(customerLegacyMapper::toResponse);
    }

    @Transactional(value = "appTransactionManager", readOnly = true)
    public Page<CustomerResponse> getCustomersByStatus(String status, Pageable pageable) {
        Long tenantId = TenantContext.getTenantId();
        if (tenantId == null) {
            return Page.empty(pageable);
        }

        if ("PENDING".equalsIgnoreCase(status)) {
            var unmapped = customerChannelGateway.findUnmappedCustomers(tenantId, pageable);
            return unmapped.map(customerLegacyMapper::toResponse);
        }

        // Default list for other statuses
        return getCustomers(pageable);
    }

    @Transactional(value = "appTransactionManager", readOnly = true)
    public CustomerStatsResponse getCustomerStats() {
        Long tenantId = TenantContext.getTenantId();
        if (tenantId == null) {
            return customerLegacyMapper.toStatsResponse(0, 0, 0, 0);
        }

        long total = customerChannelGateway.countCustomers(tenantId);
        long completed = 0; // Odoo mapped users or completed processing
        long pending = total - completed;
        long capturedPhones = 0;

        return customerLegacyMapper.toStatsResponse(total, pending, completed, capturedPhones);
    }

    public List<String> getAvailableStatuses() {
        return List.of("PENDING", "COMPLETED", "FAILED");
    }

}
