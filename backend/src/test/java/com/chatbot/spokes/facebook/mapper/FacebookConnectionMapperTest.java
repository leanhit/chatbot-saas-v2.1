package com.chatbot.spokes.facebook.mapper;

import com.chatbot.spokes.facebook.connection.model.FacebookConnection;
import com.chatbot.spokes.facebook.dto.FacebookConnectionPayload;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FacebookConnectionMapperTest {

    private final FacebookConnectionMapper mapper = new FacebookConnectionMapper();

    @Test
    void mapsCrossSpokePayloadAndPreservesFields() {
        UUID id = UUID.fromString("13814000-1dd2-11b2-8000-000000000002");
        LocalDateTime createdAt = LocalDateTime.of(2025, 1, 2, 3, 4, 5);
        LocalDateTime updatedAt = LocalDateTime.of(2025, 1, 3, 3, 4, 5);
        FacebookConnection connection = new FacebookConnection();
        connection.setId(id);
        connection.setTenantId(7L);
        connection.setBotId("bot-1");
        connection.setBotName("Support Bot");
        connection.setPageId("page-1");
        connection.setOwnerId("owner-1");
        connection.setPageAccessToken("page-access-secret");
        connection.setActive(true);
        connection.setEnabled(true);
        connection.setCreatedAt(createdAt);
        connection.setUpdatedAt(updatedAt);

        FacebookConnectionPayload payload = mapper.toPayload(connection);

        assertEquals(id, payload.id());
        assertEquals(7L, payload.tenantId());
        assertEquals("bot-1", payload.botId());
        assertEquals("Support Bot", payload.botName());
        assertEquals("page-1", payload.pageId());
        assertEquals("owner-1", payload.ownerId());
        assertEquals("page-access-secret", payload.pageAccessToken());
        assertTrue(payload.isActive());
        assertTrue(payload.isEnabled());
        assertEquals(createdAt, payload.createdAt());
        assertEquals(updatedAt, payload.updatedAt());
        assertNull(mapper.toPayload(null));
    }

    @Test
    void mapsInactiveAndDisabledConnection() {
        FacebookConnection connection = new FacebookConnection();
        connection.setActive(false);
        connection.setEnabled(false);

        FacebookConnectionPayload payload = mapper.toPayload(connection);

        assertFalse(payload.isActive());
        assertFalse(payload.isEnabled());
    }
}
