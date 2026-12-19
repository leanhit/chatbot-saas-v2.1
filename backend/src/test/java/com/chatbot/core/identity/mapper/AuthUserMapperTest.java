package com.chatbot.core.identity.mapper;

import com.chatbot.core.identity.dto.AuthUserResponse;
import com.chatbot.core.identity.dto.TokenRefreshResponse;
import com.chatbot.core.identity.dto.UserResponse;
import com.chatbot.core.identity.model.SystemRole;
import com.chatbot.core.user.model.User;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;

class AuthUserMapperTest {

    private final AuthUserMapper mapper = new AuthUserMapper();

    @Test
    void mapsOnlyPublicUserFields() {
        User user = User.builder()
                .id(10L)
                .email("user@example.test")
                .password("hashed-password")
                .systemRole(SystemRole.USER)
                .build();

        AuthUserResponse response = mapper.toResponse(user);
        JsonNode json = new ObjectMapper().valueToTree(response);

        assertEquals(10L, response.id());
        assertEquals("user@example.test", response.email());
        assertEquals("USER", response.systemRole());
        assertEquals(3, json.size());
        assertFalse(json.has("password"));
    }

    @Test
    void preservesLoginAndRefreshResponseShape() {
        AuthUserResponse user = new AuthUserResponse(10L, "user@example.test", "USER");
        UserResponse login = new UserResponse("access-token", "refresh-token", user);
        assertEquals("access-token", login.token());
        assertEquals("refresh-token", login.refreshToken());
        assertEquals(user, login.user());

        UserResponse passwordChange = new UserResponse("new-access-token", user);
        assertEquals("new-access-token", passwordChange.token());
        assertNull(passwordChange.refreshToken());
        assertEquals(user, passwordChange.user());

        TokenRefreshResponse refresh = new TokenRefreshResponse(
                "new-access", "new-refresh", null, 86400
        );
        assertEquals("Bearer", refresh.tokenType());
        assertEquals(86400L, refresh.expiresIn());
    }
}
