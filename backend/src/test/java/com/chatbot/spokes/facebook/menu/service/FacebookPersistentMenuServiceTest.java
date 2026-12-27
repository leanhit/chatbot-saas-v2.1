package com.chatbot.spokes.facebook.menu.service;

import com.chatbot.core.kernel.tenant.TenantContext;
import com.chatbot.spokes.facebook.connection.model.FacebookConnection;
import com.chatbot.spokes.facebook.connection.repository.FacebookConnectionRepository;
import com.chatbot.spokes.facebook.handler.FacebookErrorHandler;
import com.chatbot.spokes.facebook.menu.dto.FacebookPersistentMenuRequest;
import com.chatbot.spokes.facebook.token.service.FacebookTokenManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.reactive.function.client.WebClient;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class FacebookPersistentMenuServiceTest {

    @AfterEach
    void clearTenantContext() {
        TenantContext.clear();
    }

    @Test
    void buildsPostbackPersistentMenuPayload() {
        FacebookPersistentMenuService service = new FacebookPersistentMenuService(
                mock(FacebookConnectionRepository.class),
                mock(FacebookTokenManager.class),
                WebClient.builder().build(),
                new FacebookErrorHandler());
        FacebookPersistentMenuRequest request = new FacebookPersistentMenuRequest(List.of(
                new FacebookPersistentMenuRequest.LocaleMenu(
                        "default", false,
                        List.of(new FacebookPersistentMenuRequest.CallToAction(
                                "postback", "Start", "START_PAYLOAD", null, null)))));

        Map<String, Object> payload = service.buildGraphPayload(request);

        assertEquals(1, ((List<?>) payload.get("persistent_menu")).size());
    }

    @Test
    void rejectsHttpWebUrl() {
        FacebookPersistentMenuService service = new FacebookPersistentMenuService(
                mock(FacebookConnectionRepository.class),
                mock(FacebookTokenManager.class),
                WebClient.builder().build(),
                new FacebookErrorHandler());
        FacebookPersistentMenuRequest request = new FacebookPersistentMenuRequest(List.of(
                new FacebookPersistentMenuRequest.LocaleMenu(
                        "default", false,
                        List.of(new FacebookPersistentMenuRequest.CallToAction(
                                "web_url", "Open", null, "http://example.com", "full")))));

        assertThrows(IllegalArgumentException.class,
                () -> service.buildGraphPayload(request));
    }

    @Test
    void crossTenantConnectionCannotBeModified() {
        TenantContext.setTenantId(7L);
        UUID connectionId = UUID.randomUUID();
        FacebookConnectionRepository repository =
                mock(FacebookConnectionRepository.class);
        FacebookConnection otherTenant = new FacebookConnection();
        otherTenant.setTenantId(99L);
        otherTenant.setActive(true);
        when(repository.findById(connectionId)).thenReturn(Optional.of(otherTenant));
        FacebookPersistentMenuService service = new FacebookPersistentMenuService(
                repository,
                mock(FacebookTokenManager.class),
                WebClient.builder().build(),
                new FacebookErrorHandler());

        assertThrows(IllegalArgumentException.class,
                () -> service.deleteMenu(connectionId));

        verify(repository).findById(connectionId);
    }
}
