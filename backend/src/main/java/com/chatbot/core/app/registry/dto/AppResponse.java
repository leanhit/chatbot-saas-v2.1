package com.chatbot.core.app.registry.dto;

import com.chatbot.core.app.registry.model.AppType;
import com.chatbot.core.app.registry.model.AppStatus;
import lombok.Builder;

import java.time.LocalDateTime;
import java.util.List;

@Builder
public record AppResponse(
        Long id,
        String name,
        String displayName,
        String description,
        AppType appType,
        AppStatus status,
        String version,
        String apiEndpoint,
        String webhookUrl,
        Boolean isActive,
        Boolean isPublic,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        Long createdBy,
        Long updatedBy,
        List<AppConfigurationDto> configurations
) {

    @Builder
    public record AppConfigurationDto(
            Long id,
            String configKey,
            String configValue,
            String configType,
            Boolean isRequired,
            Boolean isEncrypted,
            String description,
            LocalDateTime createdAt,
            LocalDateTime updatedAt
    ) {}
}
