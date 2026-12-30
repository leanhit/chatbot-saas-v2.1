package com.chatbot.spokes.facebook.webhook.service;

import com.chatbot.spokes.facebook.handler.FacebookErrorHandler;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientResponseException;
import org.springframework.core.ParameterizedTypeReference;

import java.util.List;
import java.util.Map;

@Service
@Slf4j
public class FacebookApiGraphService {

    private final WebClient webClient;
    private final FacebookErrorHandler facebookErrorHandler;

    @Value("${facebook.autoConnect.appId}")
    private String appId;

    @Value("${facebook.autoConnect.appSecret}")
    private String appSecret;

    public FacebookApiGraphService(WebClient.Builder webClientBuilder, FacebookErrorHandler facebookErrorHandler) {
        this.webClient = webClientBuilder.baseUrl("https://graph.facebook.com/v18.0").build();
        this.facebookErrorHandler = facebookErrorHandler;
    }

    /**
     * Lấy user ID từ access token với unified error handling
     */
    public String getUserIdFromToken(String userAccessToken) {
        try {
            Map<String, Object> response = webClient.get()
                    .uri("/me?fields=id")
                    .header("Authorization", "Bearer " + userAccessToken)
                    .retrieve()
                    .bodyToMono(new ParameterizedTypeReference<Map<String, Object>>() {})
                    .block();

            return (String) response.get("id");
        } catch (WebClientResponseException e) {
            logFacebookApiError("Failed to get user ID from token", e);
            return null;
        } catch (Exception e) {
            logUnexpectedApiError("Getting Facebook user ID", e);
            return null;
        }
    }

    /**
     * Lấy danh sách pages của user với unified error handling
     */
    public List<Map<String, Object>> getUserPages(String userAccessToken) {
        try {
            String longLivedToken = getLongLivedUserToken(userAccessToken);
            if (longLivedToken == null) {
                log.error("❌ Không thể convert user token dài hạn");
                return List.of();
            }

            Map<String, Object> response = webClient.get()
                    .uri(uriBuilder -> uriBuilder
                            .path("/me/accounts")
                            .queryParam("access_token", longLivedToken)
                            .build())
                    .retrieve()
                    .bodyToMono(new ParameterizedTypeReference<Map<String, Object>>() {})
                    .block();

            if (response != null && response.get("data") instanceof List) {
                log.info("✅ Lấy danh sách fanpage thành công");
                return (List<Map<String, Object>>) response.get("data");
            }
        } catch (WebClientResponseException e) {
            logFacebookApiError("Failed to get user pages", e);
        } catch (Exception e) {
            logUnexpectedApiError("Getting Facebook user pages", e);
        }
        return List.of();
    }

    public String exchangeAuthorizationCode(String code, String redirectUri) {
        Map<String, Object> response = webClient.get()
                .uri(uriBuilder -> uriBuilder
                        .path("/oauth/access_token")
                        .queryParam("client_id", appId)
                        .queryParam("client_secret", appSecret)
                        .queryParam("redirect_uri", redirectUri)
                        .queryParam("code", code)
                        .build())
                .retrieve()
                .bodyToMono(new ParameterizedTypeReference<Map<String, Object>>() {})
                .block();
        Object accessToken = response == null ? null : response.get("access_token");
        if (!(accessToken instanceof String token) || token.isBlank()) {
            throw new IllegalStateException("Facebook authorization code exchange returned no token");
        }
        return token;
    }

    /**
     * Convert user token short term to long term với unified error handling
     */
    private String getLongLivedUserToken(String shortLivedToken) {
        try {
            Map<String, Object> response = webClient.get()
                    .uri(uriBuilder -> uriBuilder
                            .path("/oauth/access_token")
                            .queryParam("grant_type", "fb_exchange_token")
                            .queryParam("client_id", appId)
                            .queryParam("client_secret", appSecret)
                            .queryParam("fb_exchange_token", shortLivedToken)
                            .build())
                    .retrieve()
                    .bodyToMono(new ParameterizedTypeReference<Map<String, Object>>() {})
                    .block();

            if (response != null && response.get("access_token") instanceof String) {
                log.info("Convert user token long term success");
                return (String) response.get("access_token");
            }
        } catch (WebClientResponseException e) {
            logFacebookApiError("Failed to convert user token to long-lived", e);
        } catch (Exception e) {
            logUnexpectedApiError("Converting Facebook user token", e);
        }
        return null;
    }

    /**
     * Đăng ký page vào webhook
     * Uses Facebook Graph API to subscribe page to webhook for messaging events
     */
    public boolean subscribePageToWebhook(String pageId, String pageAccessToken) {
        try {
            log.info("Đăng ký webhook cho page: {}", pageId);
            
            // Subscribe to messaging events — subscribed_fields is required by FB API
            Map<String, Object> formData = Map.of(
                    "subscribed_fields", "messages,messaging_postbacks,message_deliveries,message_reads");
            Map<String, Object> response = webClient.post()
                    .uri(uriBuilder -> uriBuilder
                            .path("/{pageId}/subscribed_apps")
                            .queryParam("access_token", pageAccessToken)
                            .build(pageId))
                    .bodyValue(formData)
                    .retrieve()
                    .bodyToMono(new ParameterizedTypeReference<Map<String, Object>>() {})
                    .block();

            if (response != null && Boolean.TRUE.equals(response.get("success"))) {
                log.info("✅ Đăng ký webhook thành công cho page: {}", pageId);
                return true;
            } else {
                log.warn("⚠️ Đăng ký webhook thất bại cho page {}", pageId);
                return false;
            }
        } catch (WebClientResponseException e) {
            logFacebookApiError("Failed to subscribe page to webhook", e);
            return false;
        } catch (Exception e) {
            logUnexpectedApiError("Subscribing webhook for page " + pageId, e);
            return false;
        }
    }

    /**
     * Hủy đăng ký page khỏi webhook với unified error handling
     */
    public boolean unsubscribePageFromWebhook(String pageId, String pageAccessToken) {
        try {
            webClient.delete()
                    .uri(uriBuilder -> uriBuilder.path("/{pageId}/subscribed_apps")
                            .queryParam("access_token", pageAccessToken)
                            .build(pageId))
                    .retrieve()
                    .bodyToMono(Void.class)
                    .block();

            log.info("✅ Đã hủy webhook cho page: {}", pageId);
            return true;
        } catch (WebClientResponseException e) {
            logFacebookApiError("Failed to unsubscribe page from webhook", e);
            return false;
        } catch (Exception e) {
            logUnexpectedApiError("Unsubscribing webhook for page " + pageId, e);
            return false;
        }
    }

    /**
     * Helper method for unified Facebook API error logging
     */
    private void logFacebookApiError(String operation, WebClientResponseException e) {
        if (facebookErrorHandler.isTokenError(e)) {
            log.warn("🔑 Token error during {} (HTTP {})", operation, e.getStatusCode().value());
        } else {
            log.error("❌ Facebook API error during {} (HTTP {})", operation, e.getStatusCode().value());
        }
    }

    private void logUnexpectedApiError(String operation, Exception e) {
        log.error("{} failed ({})", operation, e.getClass().getSimpleName());
    }
}
