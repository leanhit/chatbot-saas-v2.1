package com.chatbot.spokes.facebook.webhook.service;

import com.chatbot.spokes.facebook.handler.FacebookErrorHandler;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.reactive.function.client.ClientResponse;
import org.springframework.web.reactive.function.client.ExchangeFunction;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.util.UriComponentsBuilder;
import reactor.core.publisher.Mono;

import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.Mockito.mock;

class FacebookApiGraphServiceOAuthTest {

    @Test
    void exchangesCodeServerSideWithConfiguredRedirectUri() {
        AtomicReference<java.net.URI> requestedUri = new AtomicReference<>();
        ExchangeFunction exchangeFunction = request -> {
            requestedUri.set(request.url());
            return Mono.just(ClientResponse.create(HttpStatus.OK)
                    .header("Content-Type", MediaType.APPLICATION_JSON_VALUE)
                    .body("{\"access_token\":\"exchanged-token\"}")
                    .build());
        };
        FacebookApiGraphService service = new FacebookApiGraphService(
                WebClient.builder().exchangeFunction(exchangeFunction),
                mock(FacebookErrorHandler.class));
        ReflectionTestUtils.setField(service, "appId", "facebook-app");
        ReflectionTestUtils.setField(service, "appSecret", "app-secret");

        String accessToken = service.exchangeAuthorizationCode(
                "authorization-code", "https://api.example.com/facebook/callback");

        assertEquals("exchanged-token", accessToken);
        assertNotNull(requestedUri.get());
        var query = UriComponentsBuilder.fromUri(requestedUri.get())
                .build()
                .getQueryParams();
        assertEquals("facebook-app", query.getFirst("client_id"));
        assertEquals("authorization-code", query.getFirst("code"));
        assertEquals("https://api.example.com/facebook/callback",
                query.getFirst("redirect_uri"));
    }
}
