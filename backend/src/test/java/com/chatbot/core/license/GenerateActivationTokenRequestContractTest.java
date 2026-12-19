package com.chatbot.core.license;

import com.chatbot.core.license.dto.GenerateActivationTokenRequest;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class GenerateActivationTokenRequestContractTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void licenseConfigKeepsDefaultsForMissingFieldsAndNullForExplicitNull() throws Exception {
        GenerateActivationTokenRequest defaults = objectMapper.readValue(
                "{}", GenerateActivationTokenRequest.class);
        GenerateActivationTokenRequest custom = objectMapper.readValue(
                "{\"features\":[\"chat\"],\"modules\":[\"support\"],\"limits\":{\"bots\":5},\"ignored\":true}",
                GenerateActivationTokenRequest.class);
        GenerateActivationTokenRequest explicitNulls = objectMapper.readValue(
                "{\"features\":null,\"modules\":null,\"limits\":null}",
                GenerateActivationTokenRequest.class);

        assertEquals(List.of("facebook", "zalo"), defaults.getFeatures());
        assertEquals(List.of("reengage", "ai-reply"), defaults.getModules());
        assertEquals(Map.of("bots", 2, "storage", 1000), defaults.getLimits());
        assertEquals(List.of("chat"), custom.getFeatures());
        assertEquals(List.of("support"), custom.getModules());
        assertEquals(Map.of("bots", 5), custom.getLimits());
        assertNull(explicitNulls.getFeatures());
        assertNull(explicitNulls.getModules());
        assertNull(explicitNulls.getLimits());
    }
}
