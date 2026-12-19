package com.chatbot.core.routing.dto;


import java.time.LocalDateTime;
import lombok.Builder;
import java.util.Map;

@Builder
public record EscalationContext(
        Long conversationId,
        Integer waitTimeMinutes,
        LocalDateTime lastResponseTime,
        Integer customerSatisfactionScore,
        String customerPriority,
        String customerTier,
        Map<String, Object> customData
) {
}
