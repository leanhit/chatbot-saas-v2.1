package com.chatbot.core.config.runtime.mapper;

import com.chatbot.core.config.runtime.dto.ConfigResponse;
import com.chatbot.core.config.runtime.model.RuntimeConfig;
import org.springframework.stereotype.Component;

@Component
public class RuntimeConfigMapper {

    public ConfigResponse toResponse(RuntimeConfig config) {
        if (config == null) {
            return null;
        }
        return ConfigResponse.builder()
                .id((Long) config.getId())
                .configKey(config.getConfigKey())
                .configValue(Boolean.TRUE.equals(config.getIsEncrypted())
                        ? "***ENCRYPTED***"
                        : config.getConfigValue())
                .defaultValue(config.getDefaultValue())
                .configType(config.getConfigType() != null ? config.getConfigType().name() : null)
                .configScope(config.getConfigScope() != null ? config.getConfigScope().name() : null)
                .tenantId(config.getTenantId())
                .userId(config.getUserId())
                .isEncrypted(config.getIsEncrypted())
                .isReadonly(config.getIsReadonly())
                .description(config.getDescription())
                .version(config.getVersion())
                .createdAt(config.getCreatedAt())
                .updatedAt(config.getUpdatedAt())
                .build();
    }
}
