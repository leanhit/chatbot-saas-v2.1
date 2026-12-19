package com.chatbot.core.app.registry.mapper;

import com.chatbot.core.app.registry.dto.AppResponse;
import com.chatbot.core.app.registry.model.AppConfiguration;
import com.chatbot.core.app.registry.model.AppRegistry;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Set;

@Component
public class AppRegistryMapper {

    public AppResponse toResponse(AppRegistry app) {
        if (app == null) {
            return null;
        }

        Set<AppConfiguration> configurations = app.getConfigurations();
        List<AppResponse.AppConfigurationDto> configResponses = configurations == null
                ? List.of()
                : configurations.stream().map(this::toResponse).toList();

        return AppResponse.builder()
                .id((Long) app.getId())
                .name(app.getName())
                .displayName(app.getDisplayName())
                .description(app.getDescription())
                .appType(app.getAppType())
                .status(app.getStatus())
                .version(app.getVersion())
                .apiEndpoint(app.getApiEndpoint())
                .webhookUrl(app.getWebhookUrl())
                .isActive(app.getIsActive())
                .isPublic(app.getIsPublic())
                .createdAt(app.getCreatedAt())
                .updatedAt(app.getUpdatedAt())
                .createdBy(toLong(app.getCreatedBy()))
                .updatedBy(toLong(app.getUpdatedBy()))
                .configurations(configResponses)
                .build();
    }

    private AppResponse.AppConfigurationDto toResponse(AppConfiguration config) {
        boolean encrypted = Boolean.TRUE.equals(config.getIsEncrypted());
        return AppResponse.AppConfigurationDto.builder()
                .id(config.getId())
                .configKey(config.getConfigKey())
                .configValue(encrypted ? "***ENCRYPTED***" : config.getConfigValue())
                .configType(config.getConfigType())
                .isRequired(config.getIsRequired())
                .isEncrypted(config.getIsEncrypted())
                .description(config.getDescription())
                .createdAt(config.getCreatedAt())
                .updatedAt(config.getUpdatedAt())
                .build();
    }

    private Long toLong(String value) {
        return value == null ? null : Long.valueOf(value);
    }
}
