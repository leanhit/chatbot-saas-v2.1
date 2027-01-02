package com.chatbot.core.identity.grpc;

import com.chatbot.core.identity.security.CustomUserDetails;
import com.chatbot.core.identity.service.AuthService;
import com.chatbot.core.identity.service.JwtService;
import com.chatbot.core.user.model.User;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.*;

class IdentityGrpcUserAuthenticatorTest {

    private final JwtService jwtService = mock(JwtService.class);
    private final AuthService authService = mock(AuthService.class);
    private final IdentityGrpcUserAuthenticator authenticator =
            new IdentityGrpcUserAuthenticator(jwtService, authService);

    @Test
    void returnsUserPrincipalWhenJwtIsValid() {
        User user = new User();
        user.setEmail("member@example.com");
        CustomUserDetails userDetails = new CustomUserDetails(user);
        when(jwtService.extractEmail("valid-token")).thenReturn("member@example.com");
        when(authService.loadUserByUsername("member@example.com")).thenReturn(userDetails);
        when(jwtService.validateToken("valid-token", userDetails)).thenReturn(true);

        assertSame(userDetails, authenticator.authenticate("valid-token").orElseThrow());
    }

    @Test
    void rejectsJwtWithoutEmailOrWithInvalidSignature() {
        when(jwtService.extractEmail("no-email-token")).thenReturn(null);

        assertTrue(authenticator.authenticate("no-email-token").isEmpty());
        verifyNoInteractions(authService);

        User user = new User();
        user.setEmail("member@example.com");
        CustomUserDetails userDetails = new CustomUserDetails(user);
        when(jwtService.extractEmail("invalid-token")).thenReturn("member@example.com");
        when(authService.loadUserByUsername("member@example.com")).thenReturn(userDetails);
        when(jwtService.validateToken("invalid-token", userDetails)).thenReturn(false);

        assertTrue(authenticator.authenticate("invalid-token").isEmpty());
    }
}
