package com.chatbot.spokes.facebook.webhook.service;

import com.chatbot.spokes.facebook.webhook.repository.FacebookInboundDedupRepository;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class FacebookInboundDedupRetentionWorkerTest {

    @Test
    void retentionDisabledByDefaultDoesNotDeleteRows() {
        FacebookInboundDedupRepository repository =
                mock(FacebookInboundDedupRepository.class);
        FacebookInboundDedupRetentionWorker worker =
                new FacebookInboundDedupRetentionWorker(repository);

        assertEquals(0, worker.purgeExpired());
        verifyNoInteractions(repository);
    }

    @Test
    void configuredRetentionPurgesTerminalRowsOnlyThroughRepositoryQuery() {
        FacebookInboundDedupRepository repository =
                mock(FacebookInboundDedupRepository.class);
        when(repository.purgeTerminalBefore(any(LocalDateTime.class))).thenReturn(3);
        FacebookInboundDedupRetentionWorker worker =
                new FacebookInboundDedupRetentionWorker(repository);
        ReflectionTestUtils.setField(worker, "retentionDays", 30);

        assertEquals(3, worker.purgeExpired());
        verify(repository).purgeTerminalBefore(any(LocalDateTime.class));
    }
}
