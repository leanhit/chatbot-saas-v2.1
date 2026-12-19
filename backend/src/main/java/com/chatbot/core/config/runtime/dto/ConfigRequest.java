package com.chatbot.core.config.runtime.dto;

import com.chatbot.core.config.runtime.model.ConfigScope;
import com.chatbot.core.config.runtime.model.ConfigType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record ConfigRequest(
        @NotBlank(message = "Config key is required")
        String configKey,
        String configValue,
        String defaultValue,
        @NotNull(message = "Config type is required")
        ConfigType configType,
        @NotNull(message = "Config scope is required")
        ConfigScope configScope,
        Long tenantId,
        Long userId,
        Boolean isEncrypted,
        Boolean isReadonly,
        String description
) {
    public ConfigRequest {
        if (isEncrypted == null) {
            isEncrypted = false;
        }
        if (isReadonly == null) {
            isReadonly = false;
        }
    }
}
