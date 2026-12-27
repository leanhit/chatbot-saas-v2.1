package com.chatbot.core.notification.messaging;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertThrows;

class DLQManagementServiceValidationTest {

    private final DLQManagementService service = new DLQManagementService(
            Optional.empty(),
            Optional.empty(),
            new ObjectMapper(),
            "default", "high", "low", "email", "sms", "notification", "report", "cleanup");

    @Test
    void rejectsQueueOutsideConfiguredAllowlist() {
        assertThrows(IllegalArgumentException.class, () -> service.inspectDLQ("arbitrary.dlq", 5));
        assertThrows(IllegalArgumentException.class, () -> service.clearDLQ("arbitrary.dlq"));
    }

    @Test
    void onlyAllowsReplayToMatchingOriginalQueue() {
        assertThrows(IllegalArgumentException.class,
                () -> service.replayMessage("default.dlq", "unrelated.queue", "message-id"));
    }

    @Test
    void boundsInspectionBatchSize() {
        assertThrows(IllegalArgumentException.class, () -> service.inspectDLQ("default.dlq", 101));
    }
}
