package com.chatbot.core.message.store.dto;

import lombok.Builder;

@Builder
public record EscalationTierResponse(
        Long id,
        Integer level,
        String name,
        Long timeoutSeconds,
        Boolean active,
        String description,
        String requiredRole,
        Long tenantId
) {}
