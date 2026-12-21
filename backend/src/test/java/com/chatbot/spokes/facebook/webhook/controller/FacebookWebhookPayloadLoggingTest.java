package com.chatbot.spokes.facebook.webhook.controller;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.chatbot.spokes.facebook.webhook.service.FacebookWebhookService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE;

class FacebookWebhookPayloadLoggingTest {

    @Test
    void processingErrorDoesNotLogWebhookPayload() {
        String privateMessage = "private-user-message";
        String payload = "{\"object\":\"page\",\"entry\":[{\"id\":\"page-1\","
                + "\"messaging\":[{\"sender\":{\"id\":\"user-1\"},"
                + "\"recipient\":{\"id\":\"page-1\"},\"message\":{\"mid\":\"mid-1\","
                + "\"text\":\"" + privateMessage + "\"}}]}]}";
        FacebookWebhookService service = mock(FacebookWebhookService.class);
        when(service.verifySignature(payload, null)).thenReturn(true);
        org.mockito.Mockito.doThrow(new RuntimeException("Failed while handling " + privateMessage))
                .when(service).handleWebhookEvent(any());
        FacebookWebhookController controller = new FacebookWebhookController(
                service, new ObjectMapper());

        Logger logger = (Logger) LoggerFactory.getLogger(FacebookWebhookController.class);
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);
        try {
            var response = controller.handleWebhookEvent(null, null, payload);

            assertEquals(SERVICE_UNAVAILABLE, response.getStatusCode());
            assertFalse(appender.list.stream()
                    .map(ILoggingEvent::getFormattedMessage)
                    .anyMatch(message -> message.contains(privateMessage)));
        } finally {
            logger.detachAppender(appender);
            appender.stop();
        }
    }
}
