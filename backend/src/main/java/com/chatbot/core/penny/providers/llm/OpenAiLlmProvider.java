package com.chatbot.core.penny.providers.llm;

import com.chatbot.core.penny.model.LlmProviderType;
import com.chatbot.core.penny.security.ApiKeyManager;
import com.openai.client.OpenAIClient;
import com.openai.client.okhttp.OpenAIOkHttpClient;
import com.openai.models.chat.completions.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * OpenAI LLM Provider implementation
 * Supports GPT-4o, GPT-4o-mini, GPT-3.5-turbo
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class OpenAiLlmProvider implements LlmProvider {

    private final ApiKeyManager apiKeyManager;
    private OpenAIClient client;
    private String modelName = "gpt-4o-mini";
    private boolean initialized = false;
    private volatile long lastHealthCheckMs = 0;
    private volatile boolean lastHealthResult = false;
    private static final long HEALTH_CACHE_TTL_MS = 60_000;

    @Override
    public LlmResponse generateResponse(LlmRequest request) {
        if (!initializeClient()) {
            return LlmResponse.failure("OpenAI client initialization failed - API key not configured");
        }

        long startTime = System.currentTimeMillis();
        String effectiveModel = resolveModelName(request);
        try {
            // Build messages
            List<ChatCompletionMessageParam> messages = buildMessages(request);

            // Build completion params
            ChatCompletionCreateParams.Builder paramsBuilder = ChatCompletionCreateParams.builder()
                .model(effectiveModel)
                .messages(messages);

            if (request.getTemperature() != null) {
                paramsBuilder.temperature(request.getTemperature().doubleValue());
            }
            if (request.getMaxTokens() != null) {
                paramsBuilder.maxCompletionTokens(request.getMaxTokens().longValue());
            }

            ChatCompletion completion = client.chat().completions().create(paramsBuilder.build());

            // Extract response
            String text = completion.choices().stream()
                .findFirst()
                .flatMap(choice -> choice.message().content())
                .orElse("");

            long processingTime = System.currentTimeMillis() - startTime;
            long promptTokens = completion.usage().map(u -> u.promptTokens()).orElse(0L);
            long completionTokens = completion.usage().map(u -> u.completionTokens()).orElse(0L);
            long totalTokens = completion.usage().map(u -> u.totalTokens()).orElse(0L);

            log.info("OpenAI response generated in {}ms, model: {}", processingTime, effectiveModel);

            return LlmResponse.builder()
                .success(true)
                .text(text)
                .model(effectiveModel)
                .promptTokens((int) promptTokens)
                .completionTokens((int) completionTokens)
                .totalTokens((int) totalTokens)
                .finishReason("stop")
                .processingTimeMs(processingTime)
                .build();

        } catch (Exception e) {
            log.error("OpenAI API error: {}", e.getMessage(), e);
            return LlmResponse.failure("OpenAI API request failed");
        }
    }

    /**
     * Build OpenAI chat messages, ignoring untrusted "system" entries in
     * conversation history so user/history payloads cannot override instructions.
     */
    List<ChatCompletionMessageParam> buildMessages(LlmRequest request) {
        List<ChatCompletionMessageParam> messages = new ArrayList<>();

        if (request.getSystemPrompt() != null && !request.getSystemPrompt().isEmpty()) {
            messages.add(ChatCompletionMessageParam.ofSystem(
                ChatCompletionSystemMessageParam.builder()
                    .content(request.getSystemPrompt())
                    .build()));
        }

        if (request.getConversationHistory() != null) {
            for (LlmRequest.Message msg : request.getConversationHistory()) {
                if (msg == null || msg.getRole() == null || msg.getContent() == null) {
                    continue;
                }
                switch (msg.getRole().toLowerCase()) {
                    case "user" -> messages.add(ChatCompletionMessageParam.ofUser(
                        ChatCompletionUserMessageParam.builder().content(msg.getContent()).build()));
                    case "assistant" -> messages.add(ChatCompletionMessageParam.ofAssistant(
                        ChatCompletionAssistantMessageParam.builder().content(msg.getContent()).build()));
                    default -> log.debug("Ignoring disallowed conversation history role: {}", msg.getRole());
                }
            }
        }

        if (request.getUserMessage() != null) {
            messages.add(ChatCompletionMessageParam.ofUser(
                ChatCompletionUserMessageParam.builder()
                    .content(request.getUserMessage())
                    .build()));
        }

        return messages;
    }

    @Override
    public boolean isHealthy() {
        if (!initialized || client == null) {
            return false;
        }
        // Cached real probe: list models verifies API key is still valid.
        long now = System.currentTimeMillis();
        if (now - lastHealthCheckMs < HEALTH_CACHE_TTL_MS) {
            return lastHealthResult;
        }
        try {
            client.models().list();
            lastHealthResult = true;
        } catch (Exception e) {
            log.warn("OpenAI health probe failed: {}", e.getMessage());
            lastHealthResult = false;
        }
        lastHealthCheckMs = now;
        return lastHealthResult;
    }

    @Override
    public LlmProviderType getProviderType() {
        return LlmProviderType.OPENAI;
    }

    @Override
    public String getModelName() {
        return modelName;
    }

    public void setModelName(String modelName) {
        this.modelName = modelName;
    }

    private boolean initializeClient() {
        if (initialized) {
            return true;
        }

        String apiKey = apiKeyManager.getOpenAiApiKey();
        if (apiKey == null || apiKey.isBlank()) {
            log.warn("OpenAI API key not configured");
            return false;
        }

        try {
            this.client = OpenAIOkHttpClient.builder()
                .apiKey(apiKey)
                .build();
            this.initialized = true;
            log.info("OpenAI client initialized with model: {}", modelName);
            return true;
        } catch (Exception e) {
            log.error("Failed to initialize OpenAI client: {}", e.getMessage(), e);
            return false;
        }
    }
}
