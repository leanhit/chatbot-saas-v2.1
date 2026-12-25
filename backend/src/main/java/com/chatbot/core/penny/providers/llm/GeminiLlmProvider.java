package com.chatbot.core.penny.providers.llm;

import com.chatbot.core.penny.model.LlmProviderType;
import com.chatbot.core.penny.security.ApiKeyManager;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Google Gemini LLM Provider implementation
 * Supports Gemini 1.5 Pro, Gemini 1.5 Flash
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class GeminiLlmProvider implements LlmProvider {

    private final ApiKeyManager apiKeyManager;
    private WebClient webClient;
    private String modelName = "gemini-1.5-pro";
    private static final String API_BASE = "https://generativelanguage.googleapis.com/v1beta/models";
    private volatile long lastHealthCheckMs = 0;
    private volatile boolean lastHealthResult = false;
    private static final long HEALTH_CACHE_TTL_MS = 60_000;

    @Override
    public LlmResponse generateResponse(LlmRequest request) {
        String apiKey = apiKeyManager.getGeminiApiKey();
        if (apiKey == null || apiKey.isBlank()) {
            return LlmResponse.failure("Gemini API key not configured");
        }

        long startTime = System.currentTimeMillis();
        String effectiveModel = resolveModelName(request);
        try {
            // Build request body
            Map<String, Object> body = buildRequestBody(request);

            // Make API call with API key in header instead of URL query string
            String url = String.format("%s/%s:generateContent", API_BASE, effectiveModel);

            @SuppressWarnings("unchecked")
            Map<String, Object> response = getWebClient()
                .post()
                .uri(url)
                .header("x-goog-api-key", apiKey)
                .bodyValue(body)
                .retrieve()
                .bodyToMono(Map.class)
                .timeout(Duration.ofSeconds(30))
                .block();

            long processingTime = System.currentTimeMillis() - startTime;

            // Extract response
            if (response == null) {
                return LlmResponse.failure("Gemini API returned null response");
            }

            @SuppressWarnings("unchecked")
            List<Map<String, Object>> candidates = (List<Map<String, Object>>) response.get("candidates");
            if (candidates == null || candidates.isEmpty()) {
                return LlmResponse.failure("Gemini API returned no candidates");
            }

            @SuppressWarnings("unchecked")
            Map<String, Object> contentResponse = (Map<String, Object>) candidates.get(0).get("content");
            @SuppressWarnings("unchecked")
            List<Map<String, String>> partsResponse = (List<Map<String, String>>) contentResponse.get("parts");
            String text = partsResponse.get(0).get("text");

            @SuppressWarnings("unchecked")
            Map<String, Object> usageMetadata = (Map<String, Object>) response.get("usageMetadata");

            log.info("Gemini response generated in {}ms, model: {}", processingTime, effectiveModel);

            return LlmResponse.builder()
                .success(true)
                .text(text)
                .model(effectiveModel)
                .promptTokens(usageMetadata != null ? 
                    ((Number) usageMetadata.get("promptTokenCount")).intValue() : null)
                .completionTokens(usageMetadata != null ? 
                    ((Number) usageMetadata.get("candidatesTokenCount")).intValue() : null)
                .totalTokens(usageMetadata != null ? 
                    ((Number) usageMetadata.get("totalTokenCount")).intValue() : null)
                .processingTimeMs(processingTime)
                .build();

        } catch (Exception e) {
            log.error("Gemini API error: {}", e.getMessage(), e);
            return LlmResponse.failure("Gemini API request failed");
        }
    }

    /**
     * Build Gemini request body using dedicated systemInstruction and structured
     * user/model contents instead of concatenating raw prompt text.
     */
    Map<String, Object> buildRequestBody(LlmRequest request) {
        Map<String, Object> body = new HashMap<>();

        if (request.getSystemPrompt() != null && !request.getSystemPrompt().isEmpty()) {
            body.put("systemInstruction", Map.of(
                "parts", List.of(Map.of("text", request.getSystemPrompt()))
            ));
        }

        List<Map<String, Object>> contents = new ArrayList<>();
        if (request.getConversationHistory() != null) {
            for (LlmRequest.Message msg : request.getConversationHistory()) {
                if (msg == null || msg.getRole() == null || msg.getContent() == null) {
                    continue;
                }
                String role = msg.getRole().toLowerCase();
                String geminiRole;
                if ("user".equals(role)) {
                    geminiRole = "user";
                } else if ("assistant".equals(role) || "model".equals(role)) {
                    geminiRole = "model";
                } else {
                    log.debug("Ignoring disallowed Gemini history role: {}", msg.getRole());
                    continue;
                }
                contents.add(Map.of(
                    "role", geminiRole,
                    "parts", List.of(Map.of("text", msg.getContent()))
                ));
            }
        }

        if (request.getUserMessage() != null) {
            contents.add(Map.of(
                "role", "user",
                "parts", List.of(Map.of("text", request.getUserMessage()))
            ));
        }

        body.put("contents", contents);

        Map<String, Object> generationConfig = new HashMap<>();
        if (request.getTemperature() != null) {
            generationConfig.put("temperature", request.getTemperature());
        }
        if (request.getMaxTokens() != null) {
            generationConfig.put("maxOutputTokens", request.getMaxTokens());
        }
        if (request.getTopP() != null) {
            generationConfig.put("topP", request.getTopP());
        }
        body.put("generationConfig", generationConfig);
        return body;
    }

    @Override
    public boolean isHealthy() {
        String apiKey = apiKeyManager.getGeminiApiKey();
        if (apiKey == null || apiKey.isBlank()) {
            return false;
        }
        // Cached real probe: list models verifies API key is still valid.
        long now = System.currentTimeMillis();
        if (now - lastHealthCheckMs < HEALTH_CACHE_TTL_MS) {
            return lastHealthResult;
        }
        try {
            getWebClient()
                .get()
                .uri(API_BASE)
                .header("x-goog-api-key", apiKey)
                .retrieve()
                .bodyToMono(String.class)
                .timeout(Duration.ofSeconds(5))
                .block();
            lastHealthResult = true;
        } catch (Exception e) {
            log.warn("Gemini health probe failed: {}", e.getMessage());
            lastHealthResult = false;
        }
        lastHealthCheckMs = now;
        return lastHealthResult;
    }

    @Override
    public LlmProviderType getProviderType() {
        return LlmProviderType.GEMINI;
    }

    @Override
    public String getModelName() {
        return modelName;
    }

    public void setModelName(String modelName) {
        this.modelName = modelName;
    }

    private WebClient getWebClient() {
        if (webClient == null) {
            webClient = WebClient.builder()
                .codecs(configurer -> configurer.defaultCodecs().maxInMemorySize(10 * 1024 * 1024))
                .build();
        }
        return webClient;
    }
}
