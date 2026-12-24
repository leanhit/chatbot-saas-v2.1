package com.chatbot.core.config.runtime;

import com.chatbot.core.config.runtime.dto.ConfigRequest;
import com.chatbot.core.config.runtime.dto.ConfigResponse;
import com.chatbot.core.config.runtime.exception.ConfigException;
import com.chatbot.core.config.runtime.mapper.RuntimeConfigMapper;
import com.chatbot.core.config.runtime.model.ConfigScope;
import com.chatbot.core.config.runtime.model.ConfigType;
import com.chatbot.core.config.runtime.repository.RuntimeConfigRepository;
import com.chatbot.core.config.runtime.service.RuntimeConfigService;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class RuntimeConfigScopeTest {

    private final RuntimeConfigRepository repository = mock(RuntimeConfigRepository.class);
    private final RuntimeConfigMapper mapper = mock(RuntimeConfigMapper.class);
    private final RuntimeConfigService service = new RuntimeConfigService(repository, mapper);

    @Test
    void rejectsGlobalConfigWithTenantOrUserScope() {
        ConfigRequest request = new ConfigRequest(
                "feature.flag", "true", "false", ConfigType.BOOLEAN,
                ConfigScope.GLOBAL, 10L, null, false, false, null);

        assertThrows(ConfigException.class, () -> service.createConfig(request));
        verify(repository, never()).save(any());
    }

    @Test
    void rejectsTenantConfigWithoutTenantId() {
        ConfigRequest request = new ConfigRequest(
                "feature.flag", "true", "false", ConfigType.BOOLEAN,
                ConfigScope.TENANT, null, null, false, false, null);

        assertThrows(ConfigException.class, () -> service.createConfig(request));
        verify(repository, never()).save(any());
    }

    @Test
    void rejectsUnsupportedEncryptedRuntimeConfig() {
        ConfigRequest request = new ConfigRequest(
                "secret", "value", null, ConfigType.STRING,
                ConfigScope.GLOBAL, null, null, true, false, null);

        assertThrows(ConfigException.class, () -> service.createConfig(request));
        verify(repository, never()).save(any());
    }

    @Test
    void allowsTenantScopedConfigWithTenantId() {
        ConfigRequest request = new ConfigRequest(
                "feature.flag", "true", "false", ConfigType.BOOLEAN,
                ConfigScope.TENANT, 10L, null, false, false, null);
        when(repository.findByConfigKeyAndConfigScopeAndTenantId(
                "feature.flag", ConfigScope.TENANT, 10L)).thenReturn(Optional.empty());
        when(repository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(mapper.toResponse(any())).thenReturn(ConfigResponse.builder().build());

        assertDoesNotThrow(() -> service.createConfig(request));
    }
}
