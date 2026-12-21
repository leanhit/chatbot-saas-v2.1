package com.chatbot.spokes.facebook.webhook.consumer;

import com.chatbot.spokes.facebook.webhook.processor.FacebookEventProcessor;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.doThrow;

class FacebookEventConsumerRetryTest {

    private final FacebookEventProcessor eventProcessor = mock(FacebookEventProcessor.class);
    private final FacebookEventConsumer consumer =
            new FacebookEventConsumer(eventProcessor, new ObjectMapper());

    @Test
    void malformedJsonThrowsSoKafkaCanRetryAndDeadLetterIt() {
        assertThrows(IllegalArgumentException.class, () -> consumer.consume("{invalid"));

        verifyNoInteractions(eventProcessor);
    }

    @Test
    void processorFailurePropagatesToKafkaErrorHandler() {
        doThrow(new IllegalStateException("temporary database failure"))
                .when(eventProcessor).processEvent(org.mockito.ArgumentMatchers.any());

        assertThrows(IllegalStateException.class,
                () -> consumer.consume(validEventJson()));

        verify(eventProcessor).processEvent(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void missingRequiredFieldsAreRejectedForDeadLetterHandling() {
        assertThrows(IllegalArgumentException.class,
                () -> consumer.consume("{\"tenantId\":null,\"pageId\":\"page-1\","
                        + "\"senderId\":\"user-1\",\"messaging\":{}}"));

        verifyNoInteractions(eventProcessor);
    }

    private String validEventJson() {
        return """
                {
                  "tenantId": 10,
                  "pageId": "page-1",
                  "senderId": "user-1",
                  "messaging": {
                    "sender": {"id": "user-1"},
                    "recipient": {"id": "page-1"},
                    "message": {"mid": "mid-1", "text": "hello"}
                  }
                }
                """;
    }
}
