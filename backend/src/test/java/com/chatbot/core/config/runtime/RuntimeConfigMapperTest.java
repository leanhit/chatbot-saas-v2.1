package com.chatbot.core.config.runtime;

import com.chatbot.core.config.runtime.dto.ConfigResponse;
import com.chatbot.core.config.runtime.mapper.RuntimeConfigMapper;
import com.chatbot.core.config.runtime.model.ConfigScope;
import com.chatbot.core.config.runtime.model.ConfigType;
import com.chatbot.core.config.runtime.model.RuntimeConfig;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class RuntimeConfigMapperTest {

    private final RuntimeConfigMapper mapper = new RuntimeConfigMapper();

    @Test
    void redactsEncryptedValueAndMapsScopeFields() {
        LocalDateTime createdAt = LocalDateTime.of(2026, 12, 17, 10, 0);
        LocalDateTime updatedAt = createdAt.plusMinutes(5);
        RuntimeConfig config = RuntimeConfig.builder()
                .id(10L)
                .configKey("openai.api.key")
                .configValue("secret-value")
                .defaultValue("default")
                .configType(ConfigType.STRING)
                .configScope(ConfigScope.TENANT)
                .userId(20L)
                .isEncrypted(true)
                .isReadonly(false)
                .description("API key")
                .version(3)
                .build();
        config.setTenantId(7L);
        config.setCreatedAt(createdAt);
        config.setUpdatedAt(updatedAt);

        ConfigResponse response = mapper.toResponse(config);

        assertEquals(10L, response.id());
        assertEquals("openai.api.key", response.configKey());
        assertEquals("***ENCRYPTED***", response.configValue());
        assertEquals("default", response.defaultValue());
        assertEquals("STRING", response.configType());
        assertEquals("TENANT", response.configScope());
        assertEquals(7L, response.tenantId());
        assertEquals(20L, response.userId());
        assertEquals(true, response.isEncrypted());
        assertEquals(false, response.isReadonly());
        assertEquals("API key", response.description());
        assertEquals(3, response.version());
        assertEquals(createdAt, response.createdAt());
        assertEquals(updatedAt, response.updatedAt());
    }

    @Test
    void leavesPlainValueVisibleAndHandlesNullEnums() {
        RuntimeConfig config = RuntimeConfig.builder()
                .id(11L)
                .configKey("feature.enabled")
                .configValue("true")
                .isEncrypted(false)
                .isReadonly(true)
                .build();

        ConfigResponse response = mapper.toResponse(config);
        assertEquals("true", response.configValue());
        assertEquals(true, response.isReadonly());
        assertNull(response.configType());
        assertNull(response.configScope());
        assertNull(mapper.toResponse(null));
    }
}
