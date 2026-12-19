package com.chatbot.spokes.facebook.webhook.service;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.chatbot.spokes.facebook.handler.FacebookErrorHandler;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientResponseException;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertFalse;

class FacebookApiGraphServiceLoggingTest {

    @Test
    void graphApiResponseBodyDoesNotLeakRequestToken() {
        String secretToken = "graph-access-token-secret";
        WebClientResponseException failure = WebClientResponseException.create(
                401,
                "Unauthorized",
                HttpHeaders.EMPTY,
                ("Invalid token: " + secretToken).getBytes(StandardCharsets.UTF_8),
                StandardCharsets.UTF_8);
        WebClient.Builder webClientBuilder = WebClient.builder()
                .exchangeFunction(request -> Mono.error(failure));
        FacebookErrorHandler errorHandler = new FacebookErrorHandler();
        FacebookApiGraphService service = new FacebookApiGraphService(webClientBuilder, errorHandler);

        Logger logger = (Logger) LoggerFactory.getLogger(FacebookApiGraphService.class);
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);
        try {
            service.getUserIdFromToken(secretToken);

            assertFalse(appender.list.stream()
                    .map(ILoggingEvent::getFormattedMessage)
                    .anyMatch(message -> message.contains(secretToken)));
        } finally {
            logger.detachAppender(appender);
            appender.stop();
        }
    }
}
