package com.chatbot.core.customer.service;

import com.chatbot.core.customer.dto.CustomerResponse;
import com.chatbot.core.customer.dto.CustomerStatsResponse;
import com.chatbot.core.tenant.infra.TenantContext;
import com.chatbot.spokes.facebook.user.model.FacebookUser;
import com.chatbot.spokes.facebook.user.repository.FacebookUserRepository;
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

    @Mock private FacebookUserRepository facebookUserRepository;

    @Spy private CustomerLegacyMapper customerLegacyMapper = new CustomerLegacyMapper();

    @InjectMocks
    private CustomerService service;

    private final Pageable pageable = PageRequest.of(0, 10);

    @AfterEach
    void clearTenant() {
        TenantContext.clear();
    }

    private FacebookUser fbUser(String psid, String name, Integer odooPartnerId) {
        FacebookUser u = new FacebookUser();
        u.setPsid(psid);
        u.setName(name);
        u.setProfilePic("https://pic/" + psid);
        u.setOdooPartnerId(odooPartnerId);
        u.setTenantId(1L);
        return u;
    }

    private <T> T withTenant(java.util.function.Supplier<T> fn) {
        return TenantContext.executeWithTenantId(1L, () -> fn.get());
    }

    @Test
    void getCustomersReturnsEmptyWhenNoTenant() {
        TenantContext.clear();
        Page<CustomerResponse> result = service.getCustomers(pageable);
        assertTrue(result.isEmpty());
        verifyNoInteractions(facebookUserRepository);
    }

    @Test
    void getCustomersMapsUsersToDto() {
        FacebookUser mapped = fbUser("psid-1", "Alice", 100);
        FacebookUser unmapped = fbUser("psid-2", null, null);
        when(facebookUserRepository.findByTenantId(1L, pageable))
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
        when(facebookUserRepository.findByPsidAndTenantId("psid-1", 1L))
            .thenReturn(Optional.of(fbUser("psid-1", "Bob", null)));

        CustomerResponse dto = withTenant(() -> service.getCustomerByPsid("psid-1"));

        assertEquals("Bob", dto.displayName());
        assertEquals("PENDING", dto.status());
    }

    @Test
    void getCustomerByPsidThrowsWhenMissing() {
        when(facebookUserRepository.findByPsidAndTenantId("nope", 1L)).thenReturn(Optional.empty());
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
        when(facebookUserRepository.findByTenantId(1L, pageable))
            .thenReturn(new PageImpl<>(List.of(), pageable, 0));

        Page<CustomerResponse> result = withTenant(() -> service.searchCustomers("  ", pageable));

        assertTrue(result.isEmpty());
        verify(facebookUserRepository).findByTenantId(1L, pageable);
        verify(facebookUserRepository, never()).searchByTenantIdAndNameContaining(any(), any(), any());
    }

    @Test
    void searchCustomersWithKeyword() {
        when(facebookUserRepository.searchByTenantIdAndNameContaining(1L, "ali", pageable))
            .thenReturn(new PageImpl<>(List.of(fbUser("p1", "Alice", null)), pageable, 1));

        Page<CustomerResponse> result = withTenant(() -> service.searchCustomers("  ali ", pageable));

        assertEquals(1, result.getTotalElements());
        verify(facebookUserRepository).searchByTenantIdAndNameContaining(1L, "ali", pageable);
    }

    @Test
    void getCustomersByStatusPendingUsesUnmappedQuery() {
        when(facebookUserRepository.findByPageIdAndTenantIdAndOdooPartnerIdIsNull(isNull(), eq(1L), eq(pageable)))
            .thenReturn(new PageImpl<>(List.of(fbUser("p1", "A", null)), pageable, 1));

        Page<CustomerResponse> result = withTenant(() -> service.getCustomersByStatus("pending", pageable));

        assertEquals(1, result.getTotalElements());
    }

    @Test
    void getCustomersByStatusOtherFallsBackToAll() {
        when(facebookUserRepository.findByTenantId(1L, pageable))
            .thenReturn(new PageImpl<>(List.of(), pageable, 0));

        withTenant(() -> service.getCustomersByStatus("COMPLETED", pageable));

        verify(facebookUserRepository).findByTenantId(1L, pageable);
    }

    @Test
    void getCustomerStatsComputesCounts() {
        when(facebookUserRepository.countByTenantId(1L)).thenReturn(7L);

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
        verifyNoInteractions(facebookUserRepository);
    }

    @Test
    void getAvailableStatuses() {
        assertEquals(List.of("PENDING", "COMPLETED", "FAILED"), service.getAvailableStatuses());
    }
}
