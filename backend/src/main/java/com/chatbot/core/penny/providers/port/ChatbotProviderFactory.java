package com.chatbot.core.penny.providers.port;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@Slf4j
public class ChatbotProviderFactory {

    private final Map<String, ChatbotProviderPort> providerMap;

    public ChatbotProviderFactory(List<ChatbotProviderPort> providers) {
        this.providerMap = providers.stream()
                .collect(Collectors.toMap(
                        provider -> provider.getProviderType().toUpperCase(),
                        Function.identity()));
        log.info("Chatbot provider factory initialized: {}", providerMap.keySet());
    }

    public ChatbotProviderPort getProvider(String providerType) {
        ChatbotProviderPort provider = providerMap.get(providerType.toUpperCase());
        if (provider == null) {
            throw new IllegalArgumentException("Chatbot provider not found: " + providerType);
        }
        return provider;
    }

    public Set<String> getAvailableProviders() {
        return providerMap.keySet();
    }

    public boolean hasProvider(String providerType) {
        return providerMap.containsKey(providerType.toUpperCase());
    }
}
