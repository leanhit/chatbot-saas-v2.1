package com.chatbot.core.message.usage.service;

import com.chatbot.core.message.store.repository.MessageRepository;
import com.chatbot.core.payment.plan.model.Package;
import com.chatbot.core.tenant.repository.TenantRepository;
import com.chatbot.core.tenant.service.TenantPackageService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.time.Duration;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MessageUsageServiceTest {

    @Mock private MessageRepository messageRepository;
    @Mock private TenantPackageService tenantPackageService;
    @Mock private TenantRepository tenantRepository;
    @Mock private RedisTemplate<String, String> redisTemplate;
    @Mock private ValueOperations<String, String> valueOperations;
    @Mock private UsageBillingService usageBillingService;

    private MessageUsageService service;

    @BeforeEach
    void setUp() {
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        service = new MessageUsageService(
                messageRepository, tenantPackageService, tenantRepository, redisTemplate, usageBillingService);
    }

    @Test
    void limitedPackageRecordsUsageEventWhenUnderLimit() {
        Package pkg = Package.builder().packageId("basic").name("Basic").messageLimit(10).build();
        when(tenantPackageService.getCurrentTenantPackage(7L)).thenReturn(pkg);
        when(tenantRepository.findById(7L)).thenReturn(Optional.empty());
        when(valueOperations.get(anyString())).thenReturn("4");
        when(valueOperations.increment(anyString())).thenReturn(5L);

        service.validateAndIncrementMessageCount(7L);

        verify(usageBillingService).recordEvent(
                eq(7L), isNull(), eq(UsageBillingService.EVENT_MESSAGE), eq(1L),
                argThat(key -> key.startsWith("message_usage:7:") && !key.endsWith(":5")),
                isNull());
    }

    @Test
    void limitedPackageDoesNotRecordUsageEventWhenLimitExceeded() {
        Package pkg = Package.builder().packageId("basic").name("Basic").messageLimit(5).build();
        when(tenantPackageService.getCurrentTenantPackage(7L)).thenReturn(pkg);
        when(tenantRepository.findById(7L)).thenReturn(Optional.empty());
        when(valueOperations.get(anyString())).thenReturn("5");
        when(valueOperations.increment(anyString())).thenReturn(6L);

        assertThrows(MessageUsageService.MessageLimitExceededException.class,
                () -> service.validateAndIncrementMessageCount(7L));

        verify(valueOperations).decrement(anyString());
        verify(usageBillingService, never()).recordEvent(any(), any(), any(), anyLong(), any(), any());
    }

    @Test
    void nullMessageLimitDoesNotThrowNullPointerException() {
        Package pkg = Package.builder().packageId("empty").name("Empty").messageLimit(null).build();
        when(tenantPackageService.getCurrentTenantPackage(7L)).thenReturn(pkg);
        when(tenantRepository.findById(7L)).thenReturn(Optional.empty());
        when(valueOperations.get(anyString())).thenReturn("0");

        MessageUsageService.MessageUsageInfo info = service.getCurrentUsage(7L);

        assertEquals(0, info.getTotalLimit());
        assertFalse(info.getIsUnlimited());
        assertFalse(info.getCanSendMore());
    }

    @Test
    void incrementMessageCountSetsExpiryAndUsesUniqueKeys() {
        when(tenantRepository.findById(7L)).thenReturn(Optional.empty());
        when(valueOperations.increment(anyString())).thenReturn(1L, 1L);

        service.incrementMessageCount(7L);
        service.incrementMessageCount(7L);

        verify(redisTemplate, times(2)).expire(anyString(), eq(Duration.ofDays(32)));
        ArgumentCaptor<String> keys = ArgumentCaptor.forClass(String.class);
        verify(usageBillingService, times(2)).recordEvent(
                eq(7L), isNull(), eq(UsageBillingService.EVENT_MESSAGE), eq(1L), keys.capture(), isNull());
        assertNotEquals(keys.getAllValues().get(0), keys.getAllValues().get(1));
    }
}
