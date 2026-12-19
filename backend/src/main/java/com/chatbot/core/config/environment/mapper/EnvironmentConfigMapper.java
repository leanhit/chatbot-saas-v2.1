package com.chatbot.core.config.environment.mapper;

import com.chatbot.core.config.environment.dto.EnvironmentConfigResponse;
import com.chatbot.core.config.environment.model.EnvironmentConfig;
import org.springframework.stereotype.Component;

@Component
public class EnvironmentConfigMapper {

    public EnvironmentConfigResponse toResponse(EnvironmentConfig config) {
        if (config == null) {
            return null;
        }
        return EnvironmentConfigResponse.builder()
                .id((Long) config.getId())
                .environment(config.getEnvironment())
                .configKey(config.getConfigKey())
                .configValue(Boolean.TRUE.equals(config.getIsEncrypted())
                        ? "***ENCRYPTED***"
                        : config.getConfigValue())
                .isEncrypted(config.getIsEncrypted())
                .isActive(config.getIsActive())
                .description(config.getDescription())
                .tenantId(config.getTenantId())
                .createdAt(config.getCreatedAt())
                .updatedAt(config.getUpdatedAt())
                .build();
    }
}
