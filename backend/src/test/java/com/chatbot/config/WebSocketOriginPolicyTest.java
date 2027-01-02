package com.chatbot.config;

import com.chatbot.core.kernel.security.WebSocketOriginPolicy;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class WebSocketOriginPolicyTest {

    @Test
    void permitsOnlyConfiguredExactAndSubdomainOrigins() {
        WebSocketOriginPolicy policy = new WebSocketOriginPolicy(
                "https://app.example.com,https://*.example.org");

        assertTrue(policy.allows("https://app.example.com"));
        assertTrue(policy.allows("https://tenant.example.org"));
        assertFalse(policy.allows("https://attacker.example.net"));
        assertFalse(policy.allows(null));
    }

    @Test
    void rejectsUnrestrictedWildcardConfiguration() {
        assertThrows(IllegalStateException.class, () -> new WebSocketOriginPolicy("*"));
        assertThrows(IllegalStateException.class, () -> new WebSocketOriginPolicy("https://*"));
    }
}
