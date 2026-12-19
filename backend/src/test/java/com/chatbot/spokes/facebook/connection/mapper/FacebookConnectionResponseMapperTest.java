package com.chatbot.spokes.facebook.connection.mapper;

import com.chatbot.spokes.facebook.connection.dto.FacebookConnectionResponse;
import com.chatbot.spokes.facebook.connection.model.FacebookConnection;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class FacebookConnectionResponseMapperTest {

    private final FacebookConnectionResponseMapper mapper = new FacebookConnectionResponseMapper();

    @Test
    void masksPageAccessTokenInPublicResponse() {
        LocalDateTime createdAt = LocalDateTime.of(2026, 12, 18, 9, 0);
        FacebookConnection connection = new FacebookConnection();
        connection.setId(UUID.fromString("13814000-1dd2-11b2-8000-000000000020"));
        connection.setBotId("bot-1");
        connection.setBotName("Support");
        connection.setPageId("page-1");
        connection.setPageAccessToken("raw-page-access-secret");
        connection.setFanpageUrl("https://facebook.test/page");
        connection.setEnabled(true);
        connection.setActive(true);
        connection.setCreatedAt(createdAt);
        connection.setUpdatedAt(createdAt.plusMinutes(5));

        FacebookConnectionResponse response = mapper.toResponse(connection);

        assertEquals("***MASKED***", response.pageAccessToken());
        assertEquals("page-1", response.pageId());
        assertEquals(true, response.isEnabled());
        assertEquals(true, response.isActive());
        assertNull(mapper.toResponse(null));
    }

    @Test
    void keepsNullPageAccessTokenNull() {
        FacebookConnection connection = new FacebookConnection();
        connection.setPageAccessToken(null);

        FacebookConnectionResponse response = mapper.toResponse(connection);

        assertNull(response.pageAccessToken());
    }
}
