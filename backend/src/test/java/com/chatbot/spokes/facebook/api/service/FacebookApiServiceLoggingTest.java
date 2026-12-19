package com.chatbot.spokes.facebook.api.service;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientRequestException;
import reactor.core.publisher.Mono;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;

class FacebookApiServiceLoggingTest {

    @Test
    void tokenExchangeFailureLogDoesNotExposeQueryCredentials() {
        String userToken = "user-access-token-secret";
        String clientSecret = "facebook-app-secret";
        WebClient.Builder webClientBuilder = WebClient.builder()
                .exchangeFunction(request -> Mono.error(new WebClientRequestException(
                        new IllegalStateException("connection failed"),
                        request.method(),
                        request.url(),
                        request.headers())));
        FacebookApiService service = new FacebookApiService(webClientBuilder);
        ReflectionTestUtils.setField(service, "appId", "facebook-app-id");
        ReflectionTestUtils.setField(service, "appSecret", clientSecret);

        Logger logger = (Logger) LoggerFactory.getLogger(FacebookApiService.class);
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);
        try {
            service.getUserPages(userToken);

            List<String> messages = appender.list.stream()
                    .map(ILoggingEvent::getFormattedMessage)
                    .toList();
            assertFalse(messages.stream().anyMatch(message ->
                    message.contains(userToken) || message.contains(clientSecret)));
        } finally {
            logger.detachAppender(appender);
            appender.stop();
        }
    }
}
