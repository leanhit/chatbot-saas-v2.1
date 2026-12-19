package com.chatbot.spokes.marketplace.service;

import org.junit.jupiter.api.Test;

import java.util.Base64;

import static org.junit.jupiter.api.Assertions.*;

class MarketplaceCredentialEncryptionServiceTest {

    @Test
    void encryptAndDecryptRoundTrip() {
        String key = Base64.getEncoder().encodeToString(new byte[32]);
        MarketplaceCredentialEncryptionService service =
                new MarketplaceCredentialEncryptionService(key);

        String encrypted = service.encrypt("access-token");

        assertNotNull(encrypted);
        assertNotEquals("access-token", encrypted);
        assertEquals("access-token", service.decrypt(encrypted));
    }

    @Test
    void missingKeyFailsClosed() {
        MarketplaceCredentialEncryptionService service =
                new MarketplaceCredentialEncryptionService("");

        assertThrows(IllegalStateException.class,
                () -> service.encrypt("secret"));
    }

    @Test
    void invalidKeyLengthFailsClosed() {
        String key = Base64.getEncoder().encodeToString(new byte[16]);
        MarketplaceCredentialEncryptionService service =
                new MarketplaceCredentialEncryptionService(key);

        assertThrows(IllegalStateException.class,
                () -> service.encrypt("secret"));
    }
}
