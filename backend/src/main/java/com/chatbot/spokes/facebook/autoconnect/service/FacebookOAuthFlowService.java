package com.chatbot.spokes.facebook.autoconnect.service;

import com.chatbot.spokes.facebook.autoconnect.dto.FacebookOAuthStartResponse;
import com.chatbot.spokes.facebook.webhook.service.FacebookApiGraphService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.Arrays;
import java.util.List;

@Service
public class FacebookOAuthFlowService {

    private static final long STATE_TTL_SECONDS = 600;

    private final FacebookOAuthStateService stateService;
    private final FacebookApiGraphService graphService;

    @Value("${facebook.autoConnect.appId:}")
    private String appId;

    @Value("${facebook.autoConnect.redirectUri:}")
    private String redirectUri;

    @Value("${facebook.oauth.scopes:pages_show_list,pages_messaging,pages_manage_metadata}")
    private String configuredScopes;

    public FacebookOAuthFlowService(
            FacebookOAuthStateService stateService,
            FacebookApiGraphService graphService) {
        this.stateService = stateService;
        this.graphService = graphService;
    }

    public FacebookOAuthStartResponse start(Long tenantId, String ownerId, String botId) {
        if (appId == null || appId.isBlank()
                || redirectUri == null || redirectUri.isBlank()) {
            throw new IllegalStateException(
                    "Facebook OAuth app ID and redirect URI must be configured");
        }
        String state = stateService.issue(tenantId, ownerId, botId);
        List<String> scopes = Arrays.stream(configuredScopes.split(","))
                .map(String::trim)
                .filter(scope -> !scope.isEmpty())
                .toList();
        String authorizationUrl = UriComponentsBuilder
                .fromUriString("https://www.facebook.com/v18.0/dialog/oauth")
                .queryParam("client_id", appId)
                .queryParam("redirect_uri", redirectUri)
                .queryParam("response_type", "code")
                .queryParam("scope", String.join(",", scopes))
                .queryParam("state", state)
                .build()
                .encode()
                .toUriString();
        return new FacebookOAuthStartResponse(authorizationUrl, STATE_TTL_SECONDS);
    }

    public FacebookOAuthStateService.OAuthState consumeState(String state) {
        return stateService.consume(state);
    }

    public String exchangeAuthorizationCode(String code) {
        if (code == null || code.isBlank()) {
            throw new IllegalArgumentException("Facebook authorization code is required");
        }
        if (redirectUri == null || redirectUri.isBlank()) {
            throw new IllegalStateException("Facebook OAuth redirect URI must be configured");
        }
        return graphService.exchangeAuthorizationCode(code, redirectUri);
    }
}
