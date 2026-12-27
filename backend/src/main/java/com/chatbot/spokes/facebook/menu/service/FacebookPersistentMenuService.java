package com.chatbot.spokes.facebook.menu.service;

import com.chatbot.core.kernel.tenant.TenantContext;
import com.chatbot.spokes.facebook.connection.model.FacebookConnection;
import com.chatbot.spokes.facebook.connection.repository.FacebookConnectionRepository;
import com.chatbot.spokes.facebook.handler.FacebookErrorHandler;
import com.chatbot.spokes.facebook.menu.dto.FacebookPersistentMenuRequest;
import com.chatbot.spokes.facebook.token.service.FacebookTokenManager;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientResponseException;

import java.net.URI;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
public class FacebookPersistentMenuService {

    private static final Set<String> ACTION_TYPES = Set.of("postback", "web_url");
    private static final Set<String> WEBVIEW_RATIOS =
            Set.of("compact", "tall", "full");

    private final FacebookConnectionRepository connectionRepository;
    private final FacebookTokenManager tokenManager;
    private final WebClient webClient;
    private final FacebookErrorHandler errorHandler;

    @Value("${facebook.graph.api.url:https://graph.facebook.com}")
    private String graphApiUrl;

    public FacebookPersistentMenuService(
            FacebookConnectionRepository connectionRepository,
            FacebookTokenManager tokenManager,
            WebClient webClient,
            FacebookErrorHandler errorHandler) {
        this.connectionRepository = connectionRepository;
        this.tokenManager = tokenManager;
        this.webClient = webClient;
        this.errorHandler = errorHandler;
    }

    public void setMenu(UUID connectionId, FacebookPersistentMenuRequest request) {
        FacebookConnection connection = requireConnection(connectionId);
        Map<String, Object> graphPayload = buildGraphPayload(request);
        postMenu(connection, graphPayload);
    }

    public void deleteMenu(UUID connectionId) {
        FacebookConnection connection = requireConnection(connectionId);
        String token = connection.getPageAccessToken();
        try {
            deleteWithToken(token, connection.getPageId());
        } catch (WebClientResponseException exception) {
            if (!errorHandler.isTokenExpiredError(
                    exception.getResponseBodyAsString())) {
                throw exception;
            }
            String refreshed = tokenManager.refreshToken(connection);
            if (refreshed == null || refreshed.isBlank() || refreshed.equals(token)) {
                throw exception;
            }
            deleteWithToken(refreshed, connection.getPageId());
        }
    }

    private FacebookConnection requireConnection(UUID connectionId) {
        Long tenantId = TenantContext.getTenantId();
        if (tenantId == null) {
            throw new IllegalArgumentException("Tenant context not found");
        }
        return connectionRepository.findById(connectionId)
                .filter(connection -> tenantId.equals(connection.getTenantId()))
                .filter(FacebookConnection::isActive)
                .orElseThrow(() ->
                        new IllegalArgumentException("Facebook connection not found for tenant"));
    }

    Map<String, Object> buildGraphPayload(FacebookPersistentMenuRequest request) {
        if (request == null || request.menus() == null || request.menus().isEmpty()) {
            throw new IllegalArgumentException("Persistent menu locales are required");
        }

        List<Map<String, Object>> menus = new ArrayList<>();
        for (FacebookPersistentMenuRequest.LocaleMenu localeMenu : request.menus()) {
            if (localeMenu == null || localeMenu.locale() == null
                    || localeMenu.locale().isBlank()) {
                throw new IllegalArgumentException("Persistent menu locale is required");
            }
            if (localeMenu.callToActions() == null
                    || localeMenu.callToActions().isEmpty()) {
                throw new IllegalArgumentException("Persistent menu actions are required");
            }

            Map<String, Object> menu = new LinkedHashMap<>();
            menu.put("locale", localeMenu.locale().trim());
            menu.put("composer_input_disabled", localeMenu.composerInputDisabled());
            menu.put("call_to_actions",
                    localeMenu.callToActions().stream()
                            .map(this::buildAction)
                            .toList());
            menus.add(menu);
        }
        return Map.of("persistent_menu", menus);
    }

    private Map<String, Object> buildAction(FacebookPersistentMenuRequest.CallToAction action) {
        if (action == null || action.type() == null || action.title() == null) {
            throw new IllegalArgumentException("Persistent menu action is invalid");
        }
        String type = action.type().trim().toLowerCase(Locale.ROOT);
        if (!ACTION_TYPES.contains(type)) {
            throw new IllegalArgumentException("Unsupported persistent menu action type");
        }
        if (action.title().isBlank()) {
            throw new IllegalArgumentException("Persistent menu action title is required");
        }

        Map<String, Object> graphAction = new LinkedHashMap<>();
        graphAction.put("type", type);
        graphAction.put("title", action.title().trim());
        if ("postback".equals(type)) {
            if (action.payload() == null || action.payload().isBlank()) {
                throw new IllegalArgumentException("Postback action payload is required");
            }
            graphAction.put("payload", action.payload().trim());
        } else {
            if (action.url() == null) {
                throw new IllegalArgumentException("Web URL action URL is required");
            }
            URI uri;
            try {
                uri = URI.create(action.url().trim());
            } catch (IllegalArgumentException exception) {
                throw new IllegalArgumentException("Web URL action must be an absolute HTTPS URL");
            }
            if (!uri.isAbsolute() || uri.getHost() == null
                    || !"https".equalsIgnoreCase(uri.getScheme())) {
                throw new IllegalArgumentException("Web URL action must be an absolute HTTPS URL");
            }
            graphAction.put("url", uri.toString());
            if (action.webviewHeightRatio() != null) {
                String ratio = action.webviewHeightRatio().trim().toLowerCase(Locale.ROOT);
                if (!WEBVIEW_RATIOS.contains(ratio)) {
                    throw new IllegalArgumentException("Unsupported webview height ratio");
                }
                graphAction.put("webview_height_ratio", ratio);
            }
        }
        return graphAction;
    }

    private void postMenu(FacebookConnection connection, Map<String, Object> payload) {
        String token = connection.getPageAccessToken();
        try {
            postWithToken(token, connection.getPageId(), payload);
        } catch (WebClientResponseException exception) {
            if (!errorHandler.isTokenExpiredError(
                    exception.getResponseBodyAsString())) {
                throw exception;
            }
            String refreshed = tokenManager.refreshToken(connection);
            if (refreshed == null || refreshed.isBlank() || refreshed.equals(token)) {
                throw exception;
            }
            postWithToken(refreshed, connection.getPageId(), payload);
        }
    }

    private void postWithToken(String token, String pageId, Map<String, Object> payload) {
        webClient.post()
                .uri(graphApiUrl + "/v18.0/" + pageId + "/messenger_profile")
                .header("Authorization", "Bearer " + token)
                .bodyValue(payload)
                .retrieve()
                .bodyToMono(String.class)
                .block();
    }

    private void deleteWithToken(String token, String pageId) {
        webClient.delete()
                .uri(graphApiUrl + "/v18.0/" + pageId
                        + "/messenger_profile?fields=persistent_menu")
                .header("Authorization", "Bearer " + token)
                .retrieve()
                .bodyToMono(String.class)
                .block();
    }
}
