package com.chatbot.spokes.facebook.handler;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.chatbot.spokes.facebook.exception.FacebookTokenException;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.web.reactive.function.client.WebClientResponseException;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FacebookErrorHandlerLoggingTest {

    @Test
    void tokenErrorMessageAndLogsDoNotContainProviderText() {
        String secret = "provider-echoed-access-token";
        String responseBody = "{\"error\":{\"message\":\"OAuthException: " + secret
                + "\",\"error_code\":190,\"code\":190}}";
        FacebookErrorHandler errorHandler = new FacebookErrorHandler();
        FacebookTokenException tokenException =
                errorHandler.convertToTokenException(
                        WebClientResponseException.create(
                                401,
                                "Unauthorized",
                                HttpHeaders.EMPTY,
                                responseBody.getBytes(StandardCharsets.UTF_8),
                                StandardCharsets.UTF_8),
                        "page-123");

        Logger logger = (Logger) LoggerFactory.getLogger(FacebookErrorHandler.class);
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);
        try {
            errorHandler.logTokenError(tokenException);

            assertFalse(tokenException.getMessage().contains(secret));
            assertTrue(appender.list.stream()
                    .map(ILoggingEvent::getFormattedMessage)
                    .noneMatch(message -> message.contains(secret)));
        } finally {
            logger.detachAppender(appender);
            appender.stop();
        }
    }
}
