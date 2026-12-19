package com.chatbot.core.license.mapper;

import com.chatbot.core.license.dto.DeviceBindingResponse;
import com.chatbot.core.license.dto.LicenseResponse;
import com.chatbot.core.license.model.DeviceBinding;
import com.chatbot.core.license.model.License;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;

class LicenseMapperTest {

    private final LicenseMapper mapper = new LicenseMapper();

    @Test
    void mapsLicenseFieldsAndKeepsCollectionsDetached() throws Exception {
        Instant expiresAt = Instant.parse("2025-01-02T03:04:05.123Z");
        Instant createdAt = Instant.parse("2024-01-02T03:04:05.123Z");
        Instant updatedAt = Instant.parse("2024-06-02T03:04:05.123Z");
        List<String> features = new ArrayList<>(List.of("chat", "analytics"));
        List<String> modules = new ArrayList<>(List.of("web"));
        Map<String, Integer> limits = new HashMap<>(Map.of("agents", 5));
        License license = License.builder()
                .id(10L)
                .userId(20L)
                .planName("Pro")
                .isActive(true)
                .expiresAt(expiresAt)
                .features(features)
                .modules(modules)
                .limits(limits)
                .build();
        license.setCreatedAt(createdAt);
        license.setUpdatedAt(updatedAt);

        LicenseResponse response = mapper.toResponse(license, "user@example.test");

        assertEquals(10L, response.id());
        assertEquals("Pro", response.planName());
        assertEquals(true, response.isActive());
        assertEquals(expiresAt, response.expiresAt());
        assertEquals(List.of("chat", "analytics"), response.features());
        assertEquals(List.of("web"), response.modules());
        assertEquals(Map.of("agents", 5), response.limits());
        assertNotSame(features, response.features());
        assertNotSame(modules, response.modules());
        assertNotSame(limits, response.limits());
        assertEquals(createdAt, response.createdAt());
        assertEquals(updatedAt, response.updatedAt());
        assertEquals(expiresAt.getEpochSecond(), response.exp());
        assertEquals("20", response.sub());
        assertEquals("user@example.test", response.email());
        assertEquals(1, response.schemaVersion());
        assertNull(response.licenseId());
        assertNull(response.token());

        ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());
        assertEquals("\"2025-01-02T03:04:05.123Z\"",
                objectMapper.readTree(objectMapper.writeValueAsString(response)).get("expiresAt").toString());
    }

    @Test
    void mapsDeviceBindingAndPreservesNullMappingBehavior() {
        Instant activatedAt = Instant.parse("2025-01-02T03:04:05Z");
        Instant lastSeenAt = Instant.parse("2025-02-02T03:04:05Z");
        DeviceBinding binding = DeviceBinding.builder()
                .id(11L)
                .userId(20L)
                .deviceId("device-1")
                .deviceName("Browser")
                .status("ACTIVE")
                .activatedAt(activatedAt)
                .lastSeenAt(lastSeenAt)
                .build();

        DeviceBindingResponse response = mapper.toResponse(binding);

        assertEquals(11L, response.id());
        assertEquals(20L, response.userId());
        assertEquals("device-1", response.deviceId());
        assertEquals("Browser", response.deviceName());
        assertEquals("ACTIVE", response.status());
        assertEquals(activatedAt, response.activatedAt());
        assertEquals(lastSeenAt, response.lastSeenAt());
        assertNull(mapper.toResponse((DeviceBinding) null));
        assertNull(mapper.toResponse(null, "user@example.test"));
    }
}
