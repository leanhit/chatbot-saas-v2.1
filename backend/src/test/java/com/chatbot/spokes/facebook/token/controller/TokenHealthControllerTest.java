package com.chatbot.spokes.facebook.token.controller;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.chatbot.spokes.facebook.token.service.FacebookTokenManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class TokenHealthControllerTest {

    private static final String SECRET_TOKEN = "secret-facebook-page-token";
    private MockMvc mockMvc;
    private FacebookTokenManager tokenManager;

    @BeforeEach
    void setUp() {
        tokenManager = mock(FacebookTokenManager.class);
        when(tokenManager.getValidToken("page-123")).thenReturn(SECRET_TOKEN);
        mockMvc = MockMvcBuilders.standaloneSetup(new TokenHealthController(tokenManager)).build();
    }

    @Test
    void validTokenResponseMasksSecretAndPreservesResponseFields() throws Exception {
        mockMvc.perform(get("/api/facebook/tokens/valid/{pageId}", "page-123"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.pageId").value("page-123"))
                .andExpect(jsonPath("$.data.token").value("***MASKED***"))
                .andExpect(jsonPath("$.data.tokenLength").value(SECRET_TOKEN.length()))
                .andExpect(jsonPath("$.data.tokenPreview").value("***MASKED***"))
                .andExpect(content().string(not(containsString(SECRET_TOKEN))));
    }

    @Test
    void tokenHealthFailureDoesNotLogExceptionMessage() throws Exception {
        when(tokenManager.getValidToken("page-123"))
                .thenThrow(new RuntimeException("Failure echoed " + SECRET_TOKEN));
        Logger logger = (Logger) LoggerFactory.getLogger(TokenHealthController.class);
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);
        try {
            mockMvc.perform(get("/api/facebook/tokens/valid/{pageId}", "page-123"))
                    .andExpect(status().isInternalServerError())
                    .andExpect(content().string(not(containsString(SECRET_TOKEN))));

            assertFalse(appender.list.stream()
                    .map(ILoggingEvent::getFormattedMessage)
                    .anyMatch(message -> message.contains(SECRET_TOKEN)));
        } finally {
            logger.detachAppender(appender);
            appender.stop();
        }
    }
}
