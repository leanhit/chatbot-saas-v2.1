package com.chatbot.core.kernel.security;

import org.junit.jupiter.api.Test;

import java.util.Base64;

import static org.junit.jupiter.api.Assertions.*;

class ChannelCredentialEncryptionServiceTest {

    @Test
    void encryptAndDecryptRoundTrip() {
        String key = Base64.getEncoder().encodeToString(new byte[32]);
        ChannelCredentialEncryptionService service =
                new ChannelCredentialEncryptionService(key);

        String encrypted = service.encrypt("access-token");

        assertNotNull(encrypted);
        assertNotEquals("access-token", encrypted);
        assertEquals("access-token", service.decrypt(encrypted));
    }

    @Test
    void missingKeyFailsClosed() {
        ChannelCredentialEncryptionService service =
                new ChannelCredentialEncryptionService("");

        assertThrows(IllegalStateException.class,
                () -> service.encrypt("secret"));
    }

    @Test
    void invalidKeyLengthFailsClosed() {
        String key = Base64.getEncoder().encodeToString(new byte[16]);
        ChannelCredentialEncryptionService service =
                new ChannelCredentialEncryptionService(key);

        assertThrows(IllegalStateException.class,
                () -> service.encrypt("secret"));
    }
}
