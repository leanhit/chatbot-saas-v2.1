package com.chatbot.core.penny.providers.llm;

import com.chatbot.core.penny.model.LlmProviderType;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Ollama LLM Provider implementation for local/on-premise models
 * Supports Llama 3, Mistral, and other Ollama-compatible models
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class OllamaLlmProvider implements LlmProvider {

    @Value("${penny.llm.ollama.base-url:http://localhost:11434}")
    private String baseUrl;

    private WebClient webClient;
    private String modelName = "llama3:8b";
    private volatile long lastHealthCheckMs = 0;
    private volatile boolean lastHealthResult = false;
    private static final long HEALTH_CACHE_TTL_MS = 60_000;

    @Override
    public LlmResponse generateResponse(LlmRequest request) {
        long startTime = System.currentTimeMillis();
        String effectiveModel = resolveModelName(request);
        try {
            // Build request body
            Map<String, Object> body = buildRequestBody(request, effectiveModel);

            // Make API call
            String url = String.format("%s/api/generate", baseUrl);

            @SuppressWarnings("unchecked")
            Map<String, Object> response = getWebClient()
                .post()
                .uri(url)
                .bodyValue(body)
                .retrieve()
                .bodyToMono(Map.class)
                .timeout(Duration.ofSeconds(30))
                .block();

            long processingTime = System.currentTimeMillis() - startTime;

            // Extract response
            if (response == null) {
                return LlmResponse.failure("Ollama API returned null response");
            }

            String text = (String) response.get("response");
            if (text == null) {
                return LlmResponse.failure("Ollama API returned no response text");
            }

            Number promptEvalCount = (Number) response.get("prompt_eval_count");
            Number evalCount = (Number) response.get("eval_count");

            log.info("Ollama response generated in {}ms, model: {}", processingTime, effectiveModel);

            return LlmResponse.builder()
                .success(true)
                .text(text)
                .model(effectiveModel)
                .promptTokens(promptEvalCount != null ? promptEvalCount.intValue() : null)
                .completionTokens(evalCount != null ? evalCount.intValue() : null)
                .totalTokens(promptEvalCount != null && evalCount != null ?
                    promptEvalCount.intValue() + evalCount.intValue() : null)
                .processingTimeMs(processingTime)
                .build();

        } catch (Exception e) {
            log.error("Ollama API error: {}", e.getMessage(), e);
            return LlmResponse.failure("Ollama API request failed");
        }
    }

    /**
     * Build Ollama /api/generate body using dedicated "system" field and
     * allowlisted user/assistant history labels.
     */
    Map<String, Object> buildRequestBody(LlmRequest request, String effectiveModel) {
        Map<String, Object> body = new HashMap<>();
        body.put("model", effectiveModel);
        body.put("stream", false);

        if (request.getSystemPrompt() != null && !request.getSystemPrompt().isEmpty()) {
            body.put("system", request.getSystemPrompt());
        }

        StringBuilder conversation = new StringBuilder();
        if (request.getConversationHistory() != null) {
            for (LlmRequest.Message msg : request.getConversationHistory()) {
                if (msg == null || msg.getRole() == null || msg.getContent() == null) {
                    continue;
                }
                String role = msg.getRole().toLowerCase();
                if ("user".equals(role)) {
                    conversation.append("User: ").append(msg.getContent()).append("\n");
                } else if ("assistant".equals(role)) {
                    conversation.append("Assistant: ").append(msg.getContent()).append("\n");
                } else {
                    log.debug("Ignoring disallowed Ollama history role: {}", msg.getRole());
                }
            }
        }

        if (request.getUserMessage() != null) {
            conversation.append("User: ").append(request.getUserMessage());
        }

        body.put("prompt", conversation.toString());

        Map<String, Object> options = new HashMap<>();
        if (request.getTemperature() != null) {
            options.put("temperature", request.getTemperature());
        }
        if (request.getTopP() != null) {
            options.put("top_p", request.getTopP());
        }
        if (request.getMaxTokens() != null) {
            options.put("num_predict", request.getMaxTokens());
        }
        if (!options.isEmpty()) {
            body.put("options", options);
        }
        return body;
    }

    @Override
    public boolean isHealthy() {
        // Cached probe: /api/tags verifies the Ollama server is reachable.
        long now = System.currentTimeMillis();
        if (now - lastHealthCheckMs < HEALTH_CACHE_TTL_MS) {
            return lastHealthResult;
        }
        try {
            String url = String.format("%s/api/tags", baseUrl);
            getWebClient()
                .get()
                .uri(url)
                .retrieve()
                .bodyToMono(Map.class)
                .timeout(Duration.ofSeconds(5))
                .block();
            lastHealthResult = true;
        } catch (Exception e) {
            log.warn("Ollama health check failed: {}", e.getMessage());
            lastHealthResult = false;
        }
        lastHealthCheckMs = now;
        return lastHealthResult;
    }

    @Override
    public LlmProviderType getProviderType() {
        return LlmProviderType.OLLAMA;
    }

    @Override
    public String getModelName() {
        return modelName;
    }

    public void setModelName(String modelName) {
        this.modelName = modelName;
    }

    public void setBaseUrl(String baseUrl) {
        this.baseUrl = baseUrl;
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
