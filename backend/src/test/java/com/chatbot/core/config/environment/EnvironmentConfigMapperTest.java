package com.chatbot.core.config.environment;

import com.chatbot.core.config.environment.dto.EnvironmentConfigResponse;
import com.chatbot.core.config.environment.mapper.EnvironmentConfigMapper;
import com.chatbot.core.config.environment.model.EnvironmentConfig;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class EnvironmentConfigMapperTest {

    private final EnvironmentConfigMapper mapper = new EnvironmentConfigMapper();

    @Test
    void mapsAndRedactsEnvironmentConfig() {
        LocalDateTime createdAt = LocalDateTime.of(2026, 12, 17, 10, 0);
        EnvironmentConfig config = EnvironmentConfig.builder()
                .id(10L)
                .environment("production")
                .configKey("payment.secret")
                .configValue("secret-value")
                .isEncrypted(true)
                .isActive(true)
                .description("Payment secret")
                .build();
        config.setTenantId(7L);
        config.setCreatedAt(createdAt);
        config.setUpdatedAt(createdAt.plusMinutes(5));

        EnvironmentConfigResponse response = mapper.toResponse(config);

        assertEquals(10L, response.id());
        assertEquals("production", response.environment());
        assertEquals("payment.secret", response.configKey());
        assertEquals("***ENCRYPTED***", response.configValue());
        assertEquals(true, response.isEncrypted());
        assertEquals(true, response.isActive());
        assertEquals("Payment secret", response.description());
        assertEquals(7L, response.tenantId());
        assertEquals(createdAt, response.createdAt());
        assertEquals(createdAt.plusMinutes(5), response.updatedAt());
    }

    @Test
    void leavesPlainValueVisibleAndHandlesNull() {
        EnvironmentConfig config = EnvironmentConfig.builder()
                .id(11L)
                .environment("development")
                .configKey("feature.enabled")
                .configValue("true")
                .isEncrypted(false)
                .isActive(false)
                .build();

        EnvironmentConfigResponse response = mapper.toResponse(config);

        assertEquals("true", response.configValue());
        assertEquals(false, response.isActive());
        assertNull(mapper.toResponse(null));
    }
}
