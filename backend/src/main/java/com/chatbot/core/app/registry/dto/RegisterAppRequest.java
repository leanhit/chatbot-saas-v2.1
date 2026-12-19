package com.chatbot.core.app.registry.dto;

import com.chatbot.core.app.registry.model.AppType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Builder;
import java.util.Map;

@Builder
public record RegisterAppRequest(
        @NotBlank(message = "App name is required") @Size(min = 3, max = 100, message = "App name must be between 3 and 100 characters")
        String name,
        @NotBlank(message = "Display name is required") @Size(max = 200, message = "Display name must not exceed 200 characters")
        String displayName,
        @NotBlank(message = "Description is required") @Size(max = 1000, message = "Description must not exceed 1000 characters")
        String description,
        @NotNull(message = "App type is required")
        AppType appType,
        @Size(max = 50, message = "Version must not exceed 50 characters")
        String version,
        @Size(max = 500, message = "API endpoint must not exceed 500 characters")
        String apiEndpoint,
        @Size(max = 500, message = "Webhook URL must not exceed 500 characters")
        String webhookUrl,
        String configSchema,
        String defaultConfig,
        Boolean isPublic,
        Map<String, Object> configurations
) {
    public RegisterAppRequest {
        if (isPublic == null) {
            isPublic = false;
        }
    }

    public Map<String, Object> getConfigurations() {
        return configurations;
    }
}
