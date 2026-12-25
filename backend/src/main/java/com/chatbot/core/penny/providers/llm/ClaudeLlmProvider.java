package com.chatbot.core.penny.providers.llm;

import com.chatbot.core.penny.model.LlmProviderType;
import com.chatbot.core.penny.security.ApiKeyManager;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Claude (Anthropic) LLM Provider implementation
 * Supports Claude 3.5 Sonnet, Claude 3 Haiku
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class ClaudeLlmProvider implements LlmProvider {

    private final ApiKeyManager apiKeyManager;
    private WebClient webClient;
    private String modelName = "claude-3-5-sonnet-20241022";
    private static final String API_URL = "https://api.anthropic.com/v1/messages";
    private static final String MODELS_URL = "https://api.anthropic.com/v1/models";
    private volatile long lastHealthCheckMs = 0;
    private volatile boolean lastHealthResult = false;
    private static final long HEALTH_CACHE_TTL_MS = 60_000;

    @Override
    public LlmResponse generateResponse(LlmRequest request) {
        String apiKey = apiKeyManager.getClaudeApiKey();
        if (apiKey == null || apiKey.isBlank()) {
            return LlmResponse.failure("Claude API key not configured");
        }

        long startTime = System.currentTimeMillis();
        String effectiveModel = resolveModelName(request);
        try {
            // Build request body
            Map<String, Object> body = buildRequestBody(request, effectiveModel);

            // Make API call
            Map<String, Object> response = getWebClient(apiKey)
                .post()
                .uri(API_URL)
                .headers(headers -> {
                    headers.set("x-api-key", apiKey);
                    headers.set("anthropic-version", "2023-06-01");
                    headers.set("Content-Type", "application/json");
                })
                .bodyValue(body)
                .retrieve()
                .bodyToMono(Map.class)
                .timeout(Duration.ofSeconds(30))
                .block();

            long processingTime = System.currentTimeMillis() - startTime;

            // Extract response
            if (response == null) {
                return LlmResponse.failure("Claude API returned null response");
            }

            @SuppressWarnings("unchecked")
            Map<String, Object> content = ((List<Map<String, Object>>) response.get("content")).get(0);
            String text = (String) content.get("text");

            @SuppressWarnings("unchecked")
            Map<String, Object> usage = (Map<String, Object>) response.get("usage");

            log.info("Claude response generated in {}ms, model: {}", processingTime, effectiveModel);

            return LlmResponse.builder()
                .success(true)
                .text(text)
                .model(effectiveModel)
                .promptTokens(usage != null ? ((Number) usage.get("input_tokens")).intValue() : null)
                .completionTokens(usage != null ? ((Number) usage.get("output_tokens")).intValue() : null)
                .totalTokens(usage != null ? ((Number) usage.get("input_tokens")).intValue() + 
                    ((Number) usage.get("output_tokens")).intValue() : null)
                .processingTimeMs(processingTime)
                .build();

        } catch (Exception e) {
            log.error("Claude API error: {}", e.getMessage(), e);
            return LlmResponse.failure("Claude API request failed");
        }
    }

    /**
     * Build Anthropic Messages request body, isolating system prompt in the
     * dedicated "system" field and allowing only user/assistant history roles.
     */
    Map<String, Object> buildRequestBody(LlmRequest request, String effectiveModel) {
        Map<String, Object> body = new HashMap<>();
        body.put("model", effectiveModel);
        body.put("max_tokens", request.getMaxTokens() != null ? request.getMaxTokens() : 1000);

        if (request.getTemperature() != null) {
            body.put("temperature", request.getTemperature());
        }
        if (request.getTopP() != null) {
            body.put("top_p", request.getTopP());
        }

        if (request.getSystemPrompt() != null && !request.getSystemPrompt().isEmpty()) {
            body.put("system", request.getSystemPrompt());
        }

        List<Map<String, String>> messages = new ArrayList<>();
        if (request.getConversationHistory() != null) {
            for (LlmRequest.Message msg : request.getConversationHistory()) {
                if (msg == null || msg.getRole() == null || msg.getContent() == null) {
                    continue;
                }
                String role = msg.getRole().toLowerCase();
                if (!"user".equals(role) && !"assistant".equals(role)) {
                    log.debug("Ignoring disallowed Claude history role: {}", msg.getRole());
                    continue;
                }
                Map<String, String> message = new HashMap<>();
                message.put("role", role);
                message.put("content", msg.getContent());
                messages.add(message);
            }
        }

        if (request.getUserMessage() != null) {
            Map<String, String> message = new HashMap<>();
            message.put("role", "user");
            message.put("content", request.getUserMessage());
            messages.add(message);
        }

        body.put("messages", messages);
        return body;
    }

    @Override
    public boolean isHealthy() {
        String apiKey = apiKeyManager.getClaudeApiKey();
        if (apiKey == null || apiKey.isBlank()) {
            return false;
        }
        // Cached real probe: list models verifies API key is still valid.
        long now = System.currentTimeMillis();
        if (now - lastHealthCheckMs < HEALTH_CACHE_TTL_MS) {
            return lastHealthResult;
        }
        try {
            getWebClient(apiKey)
                .get()
                .uri(MODELS_URL)
                .headers(headers -> {
                    headers.set("x-api-key", apiKey);
                    headers.set("anthropic-version", "2023-06-01");
                })
                .retrieve()
                .bodyToMono(String.class)
                .timeout(Duration.ofSeconds(5))
                .block();
            lastHealthResult = true;
        } catch (Exception e) {
            log.warn("Claude health probe failed: {}", e.getMessage());
            lastHealthResult = false;
        }
        lastHealthCheckMs = now;
        return lastHealthResult;
    }

    @Override
    public LlmProviderType getProviderType() {
        return LlmProviderType.CLAUDE;
    }

    @Override
    public String getModelName() {
        return modelName;
    }

    public void setModelName(String modelName) {
        this.modelName = modelName;
    }

    private WebClient getWebClient(String apiKey) {
        if (webClient == null) {
            webClient = WebClient.builder()
                .codecs(configurer -> configurer.defaultCodecs().maxInMemorySize(10 * 1024 * 1024))
                .build();
        }
        return webClient;
    }
}
