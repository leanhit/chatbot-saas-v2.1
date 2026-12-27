package com.chatbot.core.customer.service;

import com.chatbot.core.customer.dto.CustomerResponse;
import com.chatbot.core.customer.dto.CustomerStatsResponse;
import com.chatbot.core.customer.port.ChannelCustomerProfile;
import com.chatbot.core.customer.port.CustomerChannelGateway;
import com.chatbot.core.kernel.tenant.TenantContext;
import com.chatbot.core.customer.mapper.CustomerLegacyMapper;
import jakarta.persistence.EntityNotFoundException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CustomerServiceTest {

    @Mock private CustomerChannelGateway customerChannelGateway;

    @Spy private CustomerLegacyMapper customerLegacyMapper = new CustomerLegacyMapper();

    @InjectMocks
    private CustomerService service;

    private final Pageable pageable = PageRequest.of(0, 10);

    @AfterEach
    void clearTenant() {
        TenantContext.clear();
    }

    private ChannelCustomerProfile profile(String psid, String name, Integer odooPartnerId) {
        return new ChannelCustomerProfile(
                psid,
                name,
                "https://pic/" + psid,
                odooPartnerId != null,
                java.time.LocalDateTime.now());
    }

    private <T> T withTenant(java.util.function.Supplier<T> fn) {
        return TenantContext.executeWithTenantId(1L, () -> fn.get());
    }

    @Test
    void getCustomersReturnsEmptyWhenNoTenant() {
        TenantContext.clear();
        Page<CustomerResponse> result = service.getCustomers(pageable);
        assertTrue(result.isEmpty());
        verifyNoInteractions(customerChannelGateway);
    }

    @Test
    void getCustomersMapsUsersToDto() {
        ChannelCustomerProfile mapped = profile("psid-1", "Alice", 100);
        ChannelCustomerProfile unmapped = profile("psid-2", null, null);
        when(customerChannelGateway.findCustomers(1L, pageable))
            .thenReturn(new PageImpl<>(List.of(mapped, unmapped), pageable, 2));

        Page<CustomerResponse> result = withTenant(() -> service.getCustomers(pageable));

        assertEquals(2, result.getTotalElements());
        CustomerResponse first = result.getContent().get(0);
        assertEquals("psid-1", first.psid());
        assertEquals("Alice", first.displayName());
        assertEquals("COMPLETED", first.status()); // has odooPartnerId
        CustomerResponse second = result.getContent().get(1);
        assertEquals("PENDING", second.status()); // no odooPartnerId
        assertEquals("Customer psid-", second.displayName().substring(0, 14)); // fallback name
    }

    @Test
    void getCustomerByPsidReturnsDto() {
        when(customerChannelGateway.findCustomerByExternalId(1L, "psid-1"))
            .thenReturn(Optional.of(profile("psid-1", "Bob", null)));

        CustomerResponse dto = withTenant(() -> service.getCustomerByPsid("psid-1"));

        assertEquals("Bob", dto.displayName());
        assertEquals("PENDING", dto.status());
    }

    @Test
    void getCustomerByPsidThrowsWhenMissing() {
        when(customerChannelGateway.findCustomerByExternalId(1L, "nope")).thenReturn(Optional.empty());
        assertThrows(EntityNotFoundException.class,
            () -> withTenant(() -> service.getCustomerByPsid("nope")));
    }

    @Test
    void getCustomerByPsidThrowsWhenNoTenant() {
        TenantContext.clear();
        assertThrows(RuntimeException.class, () -> service.getCustomerByPsid("psid-1"));
    }

    @Test
    void searchCustomersBlankKeywordFallsBackToAll() {
        when(customerChannelGateway.findCustomers(1L, pageable))
            .thenReturn(new PageImpl<>(List.of(), pageable, 0));

        Page<CustomerResponse> result = withTenant(() -> service.searchCustomers("  ", pageable));

        assertTrue(result.isEmpty());
        verify(customerChannelGateway).findCustomers(1L, pageable);
        verify(customerChannelGateway, never()).searchCustomers(any(), any(), any());
    }

    @Test
    void searchCustomersWithKeyword() {
        when(customerChannelGateway.searchCustomers(1L, "ali", pageable))
            .thenReturn(new PageImpl<>(List.of(profile("p1", "Alice", null)), pageable, 1));

        Page<CustomerResponse> result = withTenant(() -> service.searchCustomers("  ali ", pageable));

        assertEquals(1, result.getTotalElements());
        verify(customerChannelGateway).searchCustomers(1L, "ali", pageable);
    }

    @Test
    void getCustomersByStatusPendingUsesUnmappedQuery() {
        when(customerChannelGateway.findUnmappedCustomers(1L, pageable))
            .thenReturn(new PageImpl<>(List.of(profile("p1", "A", null)), pageable, 1));

        Page<CustomerResponse> result = withTenant(() -> service.getCustomersByStatus("pending", pageable));

        assertEquals(1, result.getTotalElements());
    }

    @Test
    void getCustomersByStatusOtherFallsBackToAll() {
        when(customerChannelGateway.findCustomers(1L, pageable))
            .thenReturn(new PageImpl<>(List.of(), pageable, 0));

        withTenant(() -> service.getCustomersByStatus("COMPLETED", pageable));

        verify(customerChannelGateway).findCustomers(1L, pageable);
    }

    @Test
    void getCustomerStatsComputesCounts() {
        when(customerChannelGateway.countCustomers(1L)).thenReturn(7L);

        CustomerStatsResponse stats = withTenant(() -> service.getCustomerStats());

        assertEquals(7, stats.totalCustomers());
        assertEquals(7, stats.pendingCustomers()); // completed hardcoded 0
        assertEquals(0, stats.completedCustomers());
        assertEquals(0, stats.totalCapturedPhones());
    }

    @Test
    void getCustomerStatsZeroWhenNoTenant() {
        TenantContext.clear();
        CustomerStatsResponse stats = service.getCustomerStats();
        assertEquals(0, stats.totalCustomers());
        verifyNoInteractions(customerChannelGateway);
    }

    @Test
    void getAvailableStatuses() {
        assertEquals(List.of("PENDING", "COMPLETED", "FAILED"), service.getAvailableStatuses());
    }
}
