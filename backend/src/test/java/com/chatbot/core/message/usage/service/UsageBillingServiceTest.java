package com.chatbot.core.message.usage.service;

import com.chatbot.core.message.usage.repository.UsageDailyAggregateRepository;
import com.chatbot.core.message.usage.repository.UsageEventRepository;
import com.chatbot.core.payment.plan.model.Package;
import com.chatbot.core.tenant.service.TenantPackageService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UsageBillingServiceTest {

    @Mock private UsageEventRepository eventRepository;
    @Mock private UsageDailyAggregateRepository aggregateRepository;
    @Mock private TenantPackageService tenantPackageService;

    private UsageBillingService service;

    @BeforeEach
    void setUp() {
        service = new UsageBillingService(eventRepository, aggregateRepository, tenantPackageService);
    }

    @Test
    void recordEventIsIdempotentByKey() {
        when(eventRepository.existsByTenantIdAndIdempotencyKey(7L, "evt-1")).thenReturn(true);

        assertFalse(service.recordEvent(7L, 10L, "MESSAGE", 1,
                "evt-1", null));
        verify(eventRepository, never()).save(any());
    }

    @Test
    void sameIdempotencyKeyCanBeUsedByAnotherTenant() {
        when(eventRepository.existsByTenantIdAndIdempotencyKey(8L, "evt-1")).thenReturn(false);

        assertTrue(service.recordEvent(8L, 10L, "MESSAGE", 1, "evt-1", null));

        verify(eventRepository).save(argThat(event -> event.getTenantId().equals(8L)
                && event.getIdempotencyKey().equals("evt-1")));
    }

    @Test
    void aiTokenLimitRejectsWhenEstimatedUsageWouldExceedLimit() {
        Package pkg = Package.builder().aiTokenLimit(100).build();
        when(tenantPackageService.getCurrentTenantPackage(7L)).thenReturn(pkg);
        when(eventRepository.sumUnits(eq(7L), eq(UsageBillingService.EVENT_AI_TOKEN),
                any(), any())).thenReturn(90L);

        assertTrue(service.canUseAiTokens(7L, 10));
        assertFalse(service.canUseAiTokens(7L, 11));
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
