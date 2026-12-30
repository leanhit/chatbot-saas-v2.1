package com.chatbot.core.config.runtime.service;

import com.chatbot.core.config.runtime.dto.ConfigRequest;
import com.chatbot.core.config.runtime.dto.ConfigResponse;
import com.chatbot.core.config.runtime.model.RuntimeConfig;
import com.chatbot.core.config.runtime.model.ConfigScope;
import com.chatbot.core.config.runtime.repository.RuntimeConfigRepository;
import com.chatbot.core.config.runtime.mapper.RuntimeConfigMapper;
import com.chatbot.core.config.runtime.exception.ConfigException;
import com.chatbot.shared.exceptions.ErrorCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
@Transactional("configTransactionManager")
public class RuntimeConfigService {

    private final RuntimeConfigRepository runtimeConfigRepository;
    private final RuntimeConfigMapper runtimeConfigMapper;

    public ConfigResponse createConfig(ConfigRequest request) {
        log.info("Creating runtime config: {} with scope: {}", request.configKey(), request.configScope());

        validateScope(request);
        if (Boolean.TRUE.equals(request.isEncrypted())) {
            throw new ConfigException(
                    ErrorCode.BAD_REQUEST,
                    "Encrypted runtime config is not supported until server-side encryption is configured");
        }

        if (request.configScope() == ConfigScope.TENANT) {
            runtimeConfigRepository.findByConfigKeyAndConfigScopeAndTenantId(
                    request.configKey(), ConfigScope.TENANT, request.tenantId())
                    .ifPresent(config -> {
                        throw new ConfigException(ErrorCode.CONFIG_ALREADY_EXISTS, "Config already exists for this tenant");
                    });
        } else if (request.configScope() == ConfigScope.USER) {
            runtimeConfigRepository.findByConfigKeyAndConfigScopeAndUserId(
                    request.configKey(), ConfigScope.USER, request.userId())
                    .ifPresent(config -> {
                        throw new ConfigException(ErrorCode.CONFIG_ALREADY_EXISTS, "Config already exists for this user");
                    });
        } else {
            runtimeConfigRepository.findByConfigKeyAndConfigScope(
                    request.configKey(), request.configScope())
                    .ifPresent(config -> {
                        throw new ConfigException(ErrorCode.CONFIG_ALREADY_EXISTS, "Config already exists for this scope");
                    });
        }

        RuntimeConfig config = RuntimeConfig.builder()
                .configKey(request.configKey())
                .configValue(request.configValue())
                .defaultValue(request.defaultValue())
                .configType(request.configType())
                .configScope(request.configScope())
                .userId(request.userId())
                .isEncrypted(request.isEncrypted())
                .isReadonly(request.isReadonly())
                .description(request.description())
                .build();
        config.setTenantId(request.tenantId());

        RuntimeConfig savedConfig = runtimeConfigRepository.save(config);
        log.info("Created runtime config with ID: {}", savedConfig.getId());
        
        return runtimeConfigMapper.toResponse(savedConfig);
    }

    private void validateScope(ConfigRequest request) {
        if (request.configKey() == null || request.configKey().isBlank()) {
            throw new ConfigException(ErrorCode.BAD_REQUEST, "Config key is required");
        }
        if (request.configScope() == null) {
            throw new ConfigException(ErrorCode.BAD_REQUEST, "Config scope is required");
        }
        switch (request.configScope()) {
            case GLOBAL, APPLICATION -> {
                if (request.tenantId() != null || request.userId() != null) {
                    throw new ConfigException(ErrorCode.BAD_REQUEST, "Global/Application config cannot have tenant or user scope");
                }
            }
            case TENANT -> {
                if (request.tenantId() == null || request.userId() != null) {
                    throw new ConfigException(ErrorCode.BAD_REQUEST, "Tenant config requires tenantId only");
                }
            }
            case USER -> {
                if (request.userId() == null) {
                    throw new ConfigException(ErrorCode.BAD_REQUEST, "User config requires userId");
                }
            }
        }
    }

    @Transactional(value = "configTransactionManager", readOnly = true)
    public ConfigResponse getConfig(String configKey, Long tenantId, Long userId) {
        List<RuntimeConfig> configs = runtimeConfigRepository.findEffectiveConfigByKey(configKey, tenantId, userId);
        
        if (configs.isEmpty()) {
            throw new ConfigException(ErrorCode.CONFIG_NOT_FOUND, "Config not found: " + configKey);
        }

        // Return the most specific config (USER > TENANT > GLOBAL)
        RuntimeConfig config = configs.get(0);
        return runtimeConfigMapper.toResponse(config);
    }

    @Transactional(value = "configTransactionManager", readOnly = true)
    public List<ConfigResponse> getAllConfigs(Long tenantId, Long userId) {
        List<RuntimeConfig> configs = runtimeConfigRepository.findEffectiveConfigs(tenantId, userId);
        return configs.stream()
                .map(runtimeConfigMapper::toResponse)
                .collect(Collectors.toList());
    }

    public ConfigResponse updateConfig(Long configId, ConfigRequest request) {
        RuntimeConfig config = runtimeConfigRepository.findById(configId)
                .orElseThrow(() -> new ConfigException(ErrorCode.CONFIG_NOT_FOUND, "Config not found"));

        if (config.getIsReadonly()) {
            throw new ConfigException(ErrorCode.CONFIG_READONLY, "Cannot update readonly config");
        }

        config.setConfigValue(request.configValue());
        config.setDescription(request.description());
        if (Boolean.TRUE.equals(request.isEncrypted())) {
            throw new ConfigException(
                    ErrorCode.BAD_REQUEST,
                    "Encrypted runtime config is not supported until server-side encryption is configured");
        }
        config.setIsEncrypted(false);

        RuntimeConfig updatedConfig = runtimeConfigRepository.save(config);
        log.info("Updated runtime config: {}", updatedConfig.getConfigKey());
        
        return runtimeConfigMapper.toResponse(updatedConfig);
    }

    public ConfigResponse getConfigById(Long configId) {
        RuntimeConfig config = runtimeConfigRepository.findById(configId)
                .orElseThrow(() -> new ConfigException(ErrorCode.CONFIG_NOT_FOUND, "Config not found"));
        return runtimeConfigMapper.toResponse(config);
    }

    public void deleteConfig(Long configId) {
        RuntimeConfig config = runtimeConfigRepository.findById(configId)
                .orElseThrow(() -> new ConfigException(ErrorCode.CONFIG_NOT_FOUND, "Config not found"));

        if (config.getIsReadonly()) {
            throw new ConfigException(ErrorCode.CONFIG_READONLY, "Cannot delete readonly config");
        }

        runtimeConfigRepository.delete(config);
        log.info("Deleted runtime config: {}", config.getConfigKey());
    }

    @Transactional(value = "configTransactionManager", readOnly = true)
    public String getConfigValue(String configKey, Long tenantId, Long userId) {
        try {
            ConfigResponse config = getConfig(configKey, tenantId, userId);
            return config.configValue() != null ? config.configValue() : config.defaultValue();
        } catch (Exception e) {
            log.warn("Config not found: {}, returning null", configKey);
            return null;
        }
    }

    @Transactional(value = "configTransactionManager", readOnly = true)
    public String getConfigValueWithDefault(String configKey, String defaultValue, Long tenantId, Long userId) {
        String value = getConfigValue(configKey, tenantId, userId);
        return value != null ? value : defaultValue;
    }

}
