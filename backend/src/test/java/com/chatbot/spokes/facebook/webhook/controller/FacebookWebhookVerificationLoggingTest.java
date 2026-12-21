package com.chatbot.spokes.facebook.webhook.controller;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.chatbot.spokes.facebook.connection.repository.FacebookConnectionRepository;
import com.chatbot.spokes.facebook.metrics.FacebookMetricsService;
import com.chatbot.spokes.facebook.webhook.processor.FacebookEventProcessor;
import com.chatbot.spokes.facebook.webhook.service.FacebookKafkaProducer;
import com.chatbot.spokes.facebook.webhook.service.FacebookWebhookService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.Mockito.mock;

class FacebookWebhookVerificationLoggingTest {

    @Test
    void verificationTokenIsNotWrittenToControllerOrServiceLogs() {
        String secret = "webhook-verification-secret";
        FacebookWebhookService service = new FacebookWebhookService(
                mock(FacebookKafkaProducer.class),
                mock(FacebookConnectionRepository.class),
                mock(FacebookEventProcessor.class),
                mock(FacebookMetricsService.class));
        ReflectionTestUtils.setField(service, "verifyToken", secret);
        FacebookWebhookController controller = new FacebookWebhookController(
                service, new ObjectMapper());

        Logger controllerLogger = (Logger) LoggerFactory.getLogger(FacebookWebhookController.class);
        Logger serviceLogger = (Logger) LoggerFactory.getLogger(FacebookWebhookService.class);
        ListAppender<ILoggingEvent> controllerAppender = new ListAppender<>();
        ListAppender<ILoggingEvent> serviceAppender = new ListAppender<>();
        controllerAppender.start();
        serviceAppender.start();
        controllerLogger.addAppender(controllerAppender);
        serviceLogger.addAppender(serviceAppender);
        try {
            var response = controller.verifyWebhook("subscribe", "challenge-value", secret);

            assertEquals("challenge-value", response.getBody());
            List<String> messages = List.of(controllerAppender, serviceAppender).stream()
                    .flatMap(appender -> appender.list.stream())
                    .map(ILoggingEvent::getFormattedMessage)
                    .toList();
            assertFalse(messages.isEmpty());
            assertFalse(messages.stream().anyMatch(message -> message.contains(secret)));
        } finally {
            controllerLogger.detachAppender(controllerAppender);
            serviceLogger.detachAppender(serviceAppender);
            controllerAppender.stop();
            serviceAppender.stop();
        }
    }
}
