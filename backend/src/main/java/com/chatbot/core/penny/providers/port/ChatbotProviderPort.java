package com.chatbot.core.penny.providers.port;

import java.util.Map;

public interface ChatbotProviderPort {
    Map<String, Object> sendMessage(String botId, String senderId, String messageText);

    Map<String, Object> sendEvent(String botId, String senderId, String eventName, Map<String, Object> payload);

    boolean healthCheck(String botId);

    String getProviderType();
}
