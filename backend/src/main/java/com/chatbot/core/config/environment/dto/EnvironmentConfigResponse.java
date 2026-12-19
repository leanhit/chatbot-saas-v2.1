package com.chatbot.core.config.environment.dto;

import java.time.LocalDateTime;
import lombok.Builder;

@Builder
public record EnvironmentConfigResponse(
        Long id,
        String environment,
        String configKey,
        String configValue,
        Boolean isEncrypted,
        Boolean isActive,
        String description,
        Long tenantId,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {}
