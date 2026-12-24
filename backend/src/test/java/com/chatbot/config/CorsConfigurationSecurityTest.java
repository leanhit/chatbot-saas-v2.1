package com.chatbot.config;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.cors.CorsConfiguration;

import static org.junit.jupiter.api.Assertions.*;

class CorsConfigurationSecurityTest {

    @Test
    void allowsConfiguredOriginAndRejectsUnlistedOrigin() {
        SecurityConfig securityConfig = new SecurityConfig();
        ReflectionTestUtils.setField(
                securityConfig, "rawAllowedOrigins", "https://app.example.com, https://admin.example.com");

        CorsConfiguration cors = securityConfig.corsConfigurationSource()
                .getCorsConfiguration(new MockHttpServletRequest("GET", "/api/resource"));

        assertEquals("https://app.example.com", cors.checkOrigin("https://app.example.com"));
        assertNull(cors.checkOrigin("https://attacker.example.net"));
        assertTrue(cors.getAllowCredentials());
    }

    @Test
    void rejectsWildcardWhenCredentialsAreEnabled() {
        SecurityConfig securityConfig = new SecurityConfig();
        ReflectionTestUtils.setField(securityConfig, "rawAllowedOrigins", "*");

        assertThrows(IllegalStateException.class, securityConfig::corsConfigurationSource);
        ReflectionTestUtils.setField(securityConfig, "rawAllowedOrigins", "https://*");
        assertThrows(IllegalStateException.class, securityConfig::corsConfigurationSource);
    }
}
