package com.chatbot.core.message.usage.service;

import com.chatbot.core.message.usage.repository.UsageDailyAggregateRepository;
import com.chatbot.core.message.usage.repository.UsageEventRepository;
import com.chatbot.core.payment.plan.model.Package;
import com.chatbot.core.tenant.model.Tenant;
import com.chatbot.core.tenant.repository.TenantRepository;
import com.chatbot.core.tenant.service.TenantPackageService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UsageBillingServiceTest {

    @Mock private UsageEventRepository eventRepository;
    @Mock private UsageDailyAggregateRepository aggregateRepository;
    @Mock private TenantPackageService tenantPackageService;
    @Mock private TenantRepository tenantRepository;

    private UsageBillingService service;

    @BeforeEach
    void setUp() {
        service = new UsageBillingService(
                eventRepository, aggregateRepository, tenantPackageService, tenantRepository);
    }

    @Test
    void recordEventIsIdempotentByKey() {
        when(eventRepository.existsByTenantIdAndIdempotencyKey(7L, "evt-1")).thenReturn(true);

        assertFalse(service.recordEvent(7L, 10L, "MESSAGE", 1,
                "evt-1", null));
        verify(eventRepository, never()).saveAndFlush(any());
    }

    @Test
    void sameIdempotencyKeyCanBeUsedByAnotherTenant() {
        when(eventRepository.existsByTenantIdAndIdempotencyKey(8L, "evt-1")).thenReturn(false);

        assertTrue(service.recordEvent(8L, 10L, "MESSAGE", 1, "evt-1", null));

        verify(eventRepository).saveAndFlush(argThat(event -> event.getTenantId().equals(8L)
                && event.getIdempotencyKey().equals("evt-1")));
    }

    @Test
    void recordEventReturnsFalseOnConcurrentUniqueViolation() {
        when(eventRepository.existsByTenantIdAndIdempotencyKey(7L, "evt-race")).thenReturn(false);
        when(eventRepository.saveAndFlush(any()))
                .thenThrow(new DataIntegrityViolationException("duplicate key"));

        assertFalse(service.recordEvent(7L, 10L, "MESSAGE", 1, "evt-race", null));
    }

    @Test
    void resolveBillingPeriodStartUsesActivationDayWhenPresent() {
        LocalDateTime activatedAt = LocalDateTime.of(2026, 1, 31, 14, 30, 0);

        assertEquals(
                LocalDateTime.of(2026, 2, 28, 14, 30, 0),
                UsageBillingService.resolveBillingPeriodStart(
                        LocalDateTime.of(2026, 3, 10, 9, 0, 0), activatedAt));
        assertEquals(
                LocalDateTime.of(2026, 3, 31, 14, 30, 0),
                UsageBillingService.resolveBillingPeriodStart(
                        LocalDateTime.of(2026, 4, 1, 0, 0, 0), activatedAt));
    }

    @Test
    void aiTokenLimitUsesTenantActivationCycle() {
        Package pkg = Package.builder().aiTokenLimit(100).build();
        Tenant tenant = new Tenant();
        tenant.setPackageActivatedAt(LocalDateTime.of(2026, 1, 15, 8, 0, 0));
        when(tenantPackageService.getCurrentTenantPackage(7L)).thenReturn(pkg);
        when(tenantRepository.findById(7L)).thenReturn(Optional.of(tenant));
        when(eventRepository.sumUnits(eq(7L), eq(UsageBillingService.EVENT_AI_TOKEN),
                any(), any())).thenReturn(90L);

        assertTrue(service.canUseAiTokens(7L, 10));
        assertFalse(service.canUseAiTokens(7L, 11));
        verify(tenantRepository, times(2)).findById(7L);
    }

    @Test
    void aiTokenLimitAllowsUnlimitedPackage() {
        Package pkg = Package.builder().aiTokenLimit(-1).build();
        when(tenantPackageService.getCurrentTenantPackage(7L)).thenReturn(pkg);

        assertTrue(service.canUseAiTokens(7L, 999999));
        verify(eventRepository, never()).sumUnits(anyLong(), anyString(), any(), any());
    }

    @Test
    void summaryRejectsReversedPeriod() {
        assertThrows(IllegalArgumentException.class, () ->
                service.getSummary(7L, LocalDate.of(2026, 2, 1),
                        LocalDate.of(2026, 1, 1)));
    }
}
