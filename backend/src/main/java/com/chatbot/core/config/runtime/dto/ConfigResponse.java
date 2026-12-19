package com.chatbot.core.config.runtime.dto;

import java.time.LocalDateTime;
import lombok.Builder;

@Builder
public record ConfigResponse(
        Long id,
        String configKey,
        String configValue,
        String defaultValue,
        String configType,
        String configScope,
        Long tenantId,
        Long userId,
        Boolean isEncrypted,
        Boolean isReadonly,
        String description,
        Integer version,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {}
