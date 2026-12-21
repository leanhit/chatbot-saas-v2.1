package com.chatbot.spokes.facebook.webhook.repository;

import com.chatbot.config.AbstractTestcontainersIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.LocalDateTime;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

class FacebookInboundDedupRepositoryIntegrationTest extends AbstractTestcontainersIntegrationTest {

    @Autowired
    private FacebookInboundDedupRepository repository;

    @Test
    void leaseAllowsRecoveryAndFencesStaleWorker() {
        Long tenantId = 987654321L;
        String pageId = "lease-test-" + UUID.randomUUID();
        String mid = "mid-" + UUID.randomUUID();
        LocalDateTime start = LocalDateTime.now().withNano(0);
        UUID initialToken = UUID.randomUUID();
        UUID reclaimedToken = UUID.randomUUID();

        assertEquals(1, claim(tenantId, pageId, mid, initialToken, start, start.plusMinutes(15)));
        assertEquals(0, claim(tenantId, pageId, mid, UUID.randomUUID(),
                start.plusMinutes(1), start.plusMinutes(16)));
        assertEquals(1, claim(tenantId, pageId, mid, reclaimedToken,
                start.plusMinutes(16), start.plusMinutes(31)));

        assertEquals(0, repository.markProcessed(
                tenantId, pageId, mid, initialToken, start.plusMinutes(17)));
        assertEquals(1, repository.markProcessed(
                tenantId, pageId, mid, reclaimedToken, start.plusMinutes(17)));
        assertEquals(0, claim(tenantId, pageId, mid, UUID.randomUUID(),
                start.plusMinutes(18), start.plusMinutes(33)));
    }

    @Test
    void failedEventsCanBeClaimedAgain() {
        Long tenantId = 987654322L;
        String pageId = "retry-test-" + UUID.randomUUID();
        String mid = "mid-" + UUID.randomUUID();
        LocalDateTime now = LocalDateTime.now().withNano(0);
        UUID failedToken = UUID.randomUUID();
        UUID retryToken = UUID.randomUUID();

        assertEquals(1, claim(tenantId, pageId, mid, failedToken, now, now.plusMinutes(15)));
        assertEquals(1, repository.markFailed(
                tenantId, pageId, mid, failedToken, "test failure", now.plusSeconds(1)));
        assertEquals(1, claim(tenantId, pageId, mid, retryToken,
                now.plusSeconds(2), now.plusMinutes(15)));
    }

    private int claim(
            Long tenantId, String pageId, String mid, UUID token,
            LocalDateTime now, LocalDateTime leaseExpiresAt) {
        return repository.claimForProcessing(
                UUID.randomUUID(), tenantId, pageId, mid, token, leaseExpiresAt, now);
    }
}
