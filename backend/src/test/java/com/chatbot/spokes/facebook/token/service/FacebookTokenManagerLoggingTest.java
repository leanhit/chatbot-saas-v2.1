package com.chatbot.spokes.facebook.token.service;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.chatbot.spokes.facebook.api.service.FacebookApiService;
import com.chatbot.spokes.facebook.connection.model.FacebookConnection;
import com.chatbot.spokes.facebook.connection.repository.FacebookConnectionRepository;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class FacebookTokenManagerLoggingTest {

    @Test
    void refreshFailureDoesNotLogCredentialFromCause() {
        String secret = "stored-user-access-token";
        FacebookApiService apiService = mock(FacebookApiService.class);
        when(apiService.refreshPageAccessToken(secret))
                .thenThrow(new RuntimeException("Request failed: " + secret));
        FacebookTokenManager manager = new FacebookTokenManager(
                mock(FacebookConnectionRepository.class), apiService);
        FacebookConnection connection = new FacebookConnection();
        connection.setPageId("page-123");
        connection.setPageAccessToken("existing-page-token");
        connection.setUserAccessToken(secret);

        Logger logger = (Logger) LoggerFactory.getLogger(FacebookTokenManager.class);
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);
        try {
            assertEquals("existing-page-token", manager.refreshToken(connection));
            assertFalse(appender.list.stream()
                    .map(ILoggingEvent::getFormattedMessage)
                    .anyMatch(message -> message.contains(secret)));
        } finally {
            logger.detachAppender(appender);
            appender.stop();
        }
    }
}
