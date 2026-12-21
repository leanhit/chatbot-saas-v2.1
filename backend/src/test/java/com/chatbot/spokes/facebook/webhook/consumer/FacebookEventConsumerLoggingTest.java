package com.chatbot.spokes.facebook.webhook.consumer;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.chatbot.spokes.facebook.webhook.processor.FacebookEventProcessor;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

class FacebookEventConsumerLoggingTest {

    @Test
    void malformedEventPayloadIsNotIncludedInLog() {
        String privateMessage = "private-user-message";
        String malformedJson = "{\"message\":\"" + privateMessage + "\"";
        FacebookEventProcessor eventProcessor = mock(FacebookEventProcessor.class);
        FacebookEventConsumer consumer = new FacebookEventConsumer(eventProcessor, new ObjectMapper());

        Logger logger = (Logger) LoggerFactory.getLogger(FacebookEventConsumer.class);
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);
        try {
            assertThrows(IllegalArgumentException.class,
                    () -> consumer.consume(malformedJson));

            assertFalse(appender.list.stream()
                    .map(ILoggingEvent::getFormattedMessage)
                    .anyMatch(message -> message.contains(privateMessage)));
            verifyNoInteractions(eventProcessor);
        } finally {
            logger.detachAppender(appender);
            appender.stop();
        }
    }
}
