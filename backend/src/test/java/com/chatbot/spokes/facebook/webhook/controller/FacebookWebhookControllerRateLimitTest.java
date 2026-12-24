package com.chatbot.spokes.facebook.webhook.controller;

import com.chatbot.spokes.facebook.webhook.service.FacebookWebhookRateLimiter;
import com.chatbot.spokes.facebook.webhook.service.FacebookWebhookService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.lang.reflect.Constructor;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class FacebookWebhookControllerRateLimitTest {

    @Test
    void autowiredConstructorAcceptsRateLimiter() throws Exception {
        Constructor<FacebookWebhookController> threeArg = FacebookWebhookController.class.getConstructor(
                FacebookWebhookService.class, ObjectMapper.class, FacebookWebhookRateLimiter.class);
        Constructor<FacebookWebhookController> twoArg = FacebookWebhookController.class.getConstructor(
                FacebookWebhookService.class, ObjectMapper.class);

        assertTrue(threeArg.isAnnotationPresent(Autowired.class));
        assertFalse(twoArg.isAnnotationPresent(Autowired.class));
    }

    @Test
    void returnsTooManyRequestsWhenRateLimiterRejectsPage() {
        FacebookWebhookService webhookService = mock(FacebookWebhookService.class);
        FacebookWebhookRateLimiter rateLimiter = mock(FacebookWebhookRateLimiter.class);
        when(webhookService.verifySignature(any(), eq("sha256=ok"))).thenReturn(true);
        when(rateLimiter.allow(List.of("page-1"))).thenReturn(false);

        FacebookWebhookController controller = new FacebookWebhookController(
                webhookService, new ObjectMapper(), rateLimiter);

        ResponseEntity<String> response = controller.handleWebhookEvent(
                "sha256=ok", null, "{\"object\":\"page\",\"entry\":[{\"id\":\"page-1\"}]}");

        assertEquals(HttpStatus.TOO_MANY_REQUESTS, response.getStatusCode());
        verify(webhookService, never()).handleWebhookEvent(any());
    }
}
