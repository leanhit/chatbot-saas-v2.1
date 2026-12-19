package com.chatbot.core.app.registry.mapper;

import com.chatbot.core.app.registry.dto.AppResponse;
import com.chatbot.core.app.registry.model.AppConfiguration;
import com.chatbot.core.app.registry.model.AppRegistry;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class AppRegistryMapperTest {

    private final AppRegistryMapper mapper = new AppRegistryMapper();

    @Test
    void mapsConfigurationAuditFieldsAndRedactsEncryptedValue() {
        LocalDateTime createdAt = LocalDateTime.of(2026, 12, 17, 10, 0);
        LocalDateTime updatedAt = createdAt.plusHours(1);
        AppConfiguration configuration = new AppConfiguration();
        configuration.setConfigKey("apiKey");
        configuration.setConfigValue("secret-value");
        configuration.setConfigType("STRING");
        configuration.setIsRequired(true);
        configuration.setIsEncrypted(true);
        configuration.setCreatedAt(createdAt);
        configuration.setUpdatedAt(updatedAt);

        AppRegistry app = new AppRegistry();
        app.setConfigurations(Set.of(configuration));

        AppResponse response = mapper.toResponse(app);
        AppResponse.AppConfigurationDto mappedConfiguration = response.configurations().get(0);

        assertEquals("***ENCRYPTED***", mappedConfiguration.configValue());
        assertEquals(createdAt, mappedConfiguration.createdAt());
        assertEquals(updatedAt, mappedConfiguration.updatedAt());
    }

    @Test
    void serializedNestedConfigurationRetainsLegacyTimestampFields() throws Exception {
        AppConfiguration configuration = new AppConfiguration();
        configuration.setConfigKey("apiKey");
        configuration.setConfigValue("***ENCRYPTED***");
        configuration.setConfigType("STRING");
        configuration.setCreatedAt(LocalDateTime.of(2026, 12, 17, 10, 0));
        configuration.setUpdatedAt(LocalDateTime.of(2026, 12, 17, 11, 0));

        AppRegistry app = new AppRegistry();
        app.setConfigurations(Set.of(configuration));

        ObjectMapper objectMapper = new ObjectMapper()
                .registerModule(new JavaTimeModule())
                .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        JsonNode configJson = objectMapper.valueToTree(mapper.toResponse(app))
                .path("configurations").get(0);

        assertNotNull(configJson);
        assertEquals("2026-12-17T10:00:00", configJson.path("createdAt").asText());
        assertEquals("2026-12-17T11:00:00", configJson.path("updatedAt").asText());
    }
}
