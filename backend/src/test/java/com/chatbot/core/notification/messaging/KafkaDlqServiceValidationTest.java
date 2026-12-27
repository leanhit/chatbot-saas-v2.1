package com.chatbot.core.notification.messaging;

import org.junit.jupiter.api.Test;
import org.springframework.kafka.core.KafkaTemplate;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;

class KafkaDlqServiceValidationTest {

    @Test
    void rejectsTopicsOutsideConfiguredDeadLetterAllowlist() {
        KafkaDlqService service = new KafkaDlqService(mock(KafkaTemplate.class), "localhost:9092");
        try {
            assertThrows(IllegalArgumentException.class, () -> service.readDlq("untrusted.DLT", 5));
        } finally {
            service.closeAdminClient();
        }
    }

    @Test
    void rejectsInvalidReadLimitsBeforeConnectingToKafka() {
        KafkaDlqService service = new KafkaDlqService(mock(KafkaTemplate.class), "localhost:9092");
        try {
            assertThrows(IllegalArgumentException.class,
                    () -> service.readDlq("facebook-events.DLT", 0));
            assertThrows(IllegalArgumentException.class,
                    () -> service.readDlq("facebook-events.DLT", 501));
        } finally {
            service.closeAdminClient();
        }
    }
}
