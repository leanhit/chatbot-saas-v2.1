package com.chatbot.core.customer.service;

import com.chatbot.core.customer.dto.CustomerResponse;
import com.chatbot.core.customer.dto.CustomerStatsResponse;
import com.chatbot.core.customer.mapper.CustomerLegacyMapper;
import com.chatbot.core.tenant.infra.TenantContext;
import com.chatbot.spokes.facebook.user.model.FacebookUser;
import com.chatbot.spokes.facebook.user.repository.FacebookUserRepository;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class CustomerService {

    private final FacebookUserRepository facebookUserRepository;
    private final CustomerLegacyMapper customerLegacyMapper;

    @Transactional(readOnly = true)
    public Page<CustomerResponse> getCustomers(Pageable pageable) {
        Long tenantId = TenantContext.getTenantId();
        if (tenantId == null) {
            log.warn("No tenant ID found in context when fetching customers");
            return Page.empty(pageable);
        }

        Page<FacebookUser> usersPage = facebookUserRepository.findByTenantId(tenantId, pageable);
        return usersPage.map(customerLegacyMapper::toResponse);
    }

    @Transactional(readOnly = true)
    public CustomerResponse getCustomerByPsid(String psid) {
        Long tenantId = TenantContext.getTenantId();
        if (tenantId == null) {
            throw new RuntimeException("No tenant ID found in context");
        }

        FacebookUser user = facebookUserRepository.findByPsidAndTenantId(psid, tenantId)
                .orElseThrow(() -> new EntityNotFoundException("Customer not found with PSID: " + psid));

        return customerLegacyMapper.toResponse(user);
    }

    @Transactional(readOnly = true)
    public Page<CustomerResponse> searchCustomers(String keyword, Pageable pageable) {
        Long tenantId = TenantContext.getTenantId();
        if (tenantId == null) {
            return Page.empty(pageable);
        }

        if (keyword == null || keyword.trim().isEmpty()) {
            return getCustomers(pageable);
        }

        Page<FacebookUser> usersPage = facebookUserRepository.searchByTenantIdAndNameContaining(tenantId, keyword.trim(), pageable);
        return usersPage.map(customerLegacyMapper::toResponse);
    }

    @Transactional(readOnly = true)
    public Page<CustomerResponse> getCustomersByStatus(String status, Pageable pageable) {
        Long tenantId = TenantContext.getTenantId();
        if (tenantId == null) {
            return Page.empty(pageable);
        }

        if ("PENDING".equalsIgnoreCase(status)) {
            Page<FacebookUser> unmapped = facebookUserRepository.findByPageIdAndTenantIdAndOdooPartnerIdIsNull(null, tenantId, pageable);
            return unmapped.map(customerLegacyMapper::toResponse);
        }

        // Default list for other statuses
        return getCustomers(pageable);
    }

    @Transactional(readOnly = true)
    public CustomerStatsResponse getCustomerStats() {
        Long tenantId = TenantContext.getTenantId();
        if (tenantId == null) {
            return customerLegacyMapper.toStatsResponse(0, 0, 0, 0);
        }

        long total = facebookUserRepository.countByTenantId(tenantId);
        long completed = 0; // Odoo mapped users or completed processing
        long pending = total - completed;
        long capturedPhones = 0;

        return customerLegacyMapper.toStatsResponse(total, pending, completed, capturedPhones);
    }

    public List<String> getAvailableStatuses() {
        return List.of("PENDING", "COMPLETED", "FAILED");
    }

}
