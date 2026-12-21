package com.chatbot.spokes.facebook.autoconnect.service;

import com.chatbot.spokes.facebook.webhook.service.FacebookApiGraphService;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.util.UriComponentsBuilder;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class FacebookOAuthFlowServiceTest {

    @Test
    void startBuildsOAuthUrlWithBoundStateAndConfiguredCallback() {
        FacebookOAuthStateService stateService = mock(FacebookOAuthStateService.class);
        FacebookApiGraphService graphService = mock(FacebookApiGraphService.class);
        when(stateService.issue(7L, "owner@example.com", "bot-1"))
                .thenReturn("opaque-state");
        FacebookOAuthFlowService service =
                new FacebookOAuthFlowService(stateService, graphService);
        ReflectionTestUtils.setField(service, "appId", "facebook-app");
        ReflectionTestUtils.setField(
                service, "redirectUri", "https://api.example.com/facebook/callback");
        ReflectionTestUtils.setField(
                service, "configuredScopes",
                "pages_show_list,pages_messaging,pages_manage_metadata");

        var result = service.start(7L, "owner@example.com", "bot-1");
        var query = UriComponentsBuilder.fromUriString(result.authorizationUrl())
                .build()
                .getQueryParams();

        assertEquals("facebook-app", query.getFirst("client_id"));
        assertEquals("https://api.example.com/facebook/callback",
                query.getFirst("redirect_uri"));
        assertEquals("code", query.getFirst("response_type"));
        assertEquals("opaque-state", query.getFirst("state"));
        assertEquals(600, result.stateExpiresInSeconds());
    }

    @Test
    void refusesToStartWithoutRegisteredCallbackUri() {
        FacebookOAuthFlowService service = new FacebookOAuthFlowService(
                mock(FacebookOAuthStateService.class),
                mock(FacebookApiGraphService.class));
        ReflectionTestUtils.setField(service, "appId", "facebook-app");
        ReflectionTestUtils.setField(service, "redirectUri", "");

        assertThrows(IllegalStateException.class,
                () -> service.start(7L, "owner@example.com", "bot-1"));
    }
}
