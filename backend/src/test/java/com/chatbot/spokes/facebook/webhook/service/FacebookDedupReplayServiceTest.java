package com.chatbot.spokes.facebook.webhook.service;

import com.chatbot.core.kernel.tenant.TenantContext;
import com.chatbot.spokes.facebook.webhook.repository.FacebookInboundDedupRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class FacebookDedupReplayServiceTest {

    @AfterEach
    void clearTenantContext() {
        TenantContext.clear();
    }

    @Test
    void resetsTerminalDedupOnlyWithinCurrentTenant() {
        TenantContext.setTenantId(7L);
        FacebookInboundDedupRepository repository =
                mock(FacebookInboundDedupRepository.class);
        when(repository.resetForReplay(
                eq(7L), eq("page-1"), eq("mid-1"),
                any(LocalDateTime.class))).thenReturn(1);
        FacebookDedupReplayService service =
                new FacebookDedupReplayService(repository);

        assertTrue(service.resetForReplay("page-1", "mid-1"));
        verify(repository).resetForReplay(
                eq(7L), eq("page-1"), eq("mid-1"),
                any(LocalDateTime.class));
    }

    @Test
    void returnsFalseWhenDedupIsMissingOrProcessing() {
        TenantContext.setTenantId(7L);
        FacebookInboundDedupRepository repository =
                mock(FacebookInboundDedupRepository.class);
        when(repository.resetForReplay(
                eq(7L), eq("page-1"), eq("mid-1"),
                any(LocalDateTime.class))).thenReturn(0);
        FacebookDedupReplayService service =
                new FacebookDedupReplayService(repository);

        assertFalse(service.resetForReplay("page-1", "mid-1"));
    }

    @Test
    void rejectsBlankReplayIdentifiers() {
        TenantContext.setTenantId(7L);
        FacebookDedupReplayService service =
                new FacebookDedupReplayService(
                        mock(FacebookInboundDedupRepository.class));

        assertThrows(IllegalArgumentException.class,
                () -> service.resetForReplay(" ", "mid-1"));
        assertThrows(IllegalArgumentException.class,
                () -> service.resetForReplay("page-1", " "));
    }
}
