package com.chatbot.spokes.facebook.outbound.service;

import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

class FacebookMessagingWindowPolicyTest {

    private final FacebookMessagingWindowPolicy policy =
            new FacebookMessagingWindowPolicy();
    private final LocalDateTime now = LocalDateTime.of(2026, 12, 20, 10, 0);

    @Test
    void allowsStandardResponseAt24HourBoundary() {
        assertTrue(policy.validate(now.minusHours(24), null, now));
    }

    @Test
    void rejectsOutsideWindowWithoutMessagingTag() {
        assertFalse(policy.validate(now.minusHours(24).minusSeconds(1), null, now));
    }

    @Test
    void allowsMessagingTagOutsideWindow() {
        assertTrue(policy.validate(
                now.minusHours(25), "POST_PURCHASE_UPDATE", now));
    }

    @Test
    void rejectsUnsupportedMessagingTag() {
        assertThrows(IllegalArgumentException.class,
                () -> policy.normalizeMessagingTag("UNRECOGNIZED_TAG"));
    }

    @Test
    void limitsHumanAgentTagToSevenDays() {
        assertTrue(policy.validate(now.minusDays(7), "HUMAN_AGENT", now));
        assertFalse(policy.validate(
                now.minusDays(7).minusSeconds(1), "HUMAN_AGENT", now));
    }

    @Test
    void rejectsMissingOrFutureInboundTimestamp() {
        assertFalse(policy.validate(null, null, now));
        assertFalse(policy.validate(now.plusSeconds(1), null, now));
    }

    @Test
    void requiresDeclaredPurposeMatchingMessagingTag() {
        assertEquals("POST_PURCHASE_UPDATE",
                policy.normalizeMessagingTagUseCase(
                        "POST_PURCHASE_UPDATE", "POST_PURCHASE_UPDATE"));
        assertThrows(IllegalArgumentException.class,
                () -> policy.normalizeMessagingTagUseCase(
                        "POST_PURCHASE_UPDATE", null));
        assertThrows(IllegalArgumentException.class,
                () -> policy.normalizeMessagingTagUseCase(
                        "POST_PURCHASE_UPDATE", "HUMAN_AGENT_SUPPORT"));
    }
}
