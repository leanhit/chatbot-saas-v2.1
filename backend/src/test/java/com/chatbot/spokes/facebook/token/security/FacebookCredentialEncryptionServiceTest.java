package com.chatbot.spokes.facebook.token.security;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Base64;
import java.util.HashMap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FacebookCredentialEncryptionServiceTest {

    @Test
    void encryptsWithAuthenticatedCiphertextAndDecrypts() {
        FacebookCredentialEncryptionProperties properties = properties();
        FacebookCredentialEncryptionService service =
                new FacebookCredentialEncryptionService(properties);
        String token = "page-access-token-secret";

        String ciphertext = service.encrypt(token);

        assertTrue(ciphertext.startsWith("fbenc:v1:"));
        assertFalse(ciphertext.contains(token));
        assertEquals(token, service.decrypt(ciphertext));
        assertEquals("legacy-plaintext-token", service.decrypt("legacy-plaintext-token"));
    }

    @Test
    void rotatesCiphertextUsingCurrentKeyWhileRetainingOldKeyForDecryption() {
        FacebookCredentialEncryptionProperties properties = properties();
        FacebookCredentialEncryptionService service =
                new FacebookCredentialEncryptionService(properties);
        String ciphertextV1 = service.encrypt("page-token");
        properties.getKeys().put("v2", Base64.getEncoder().encodeToString(new byte[32]));
        properties.setCurrentKeyVersion("v2");

        String ciphertextV2 = service.rotate(ciphertextV1);

        assertTrue(ciphertextV2.startsWith("fbenc:v2:"));
        assertEquals("page-token", service.decrypt(ciphertextV2));
    }

    @Test
    void rejectsTamperedCiphertext() {
        FacebookCredentialEncryptionService service =
                new FacebookCredentialEncryptionService(properties());
        String ciphertext = service.encrypt("page-token");
        int payloadStart = ciphertext.lastIndexOf(':') + 1;
        byte[] payload = Base64.getDecoder().decode(ciphertext.substring(payloadStart));
        payload[payload.length - 1] ^= 1;
        String tampered = ciphertext.substring(0, payloadStart)
                + Base64.getEncoder().encodeToString(payload);

        assertThrows(IllegalStateException.class, () -> service.decrypt(tampered));
    }

    @Test
    void failsEncryptionWhenCurrentKeyIsMissing() {
        FacebookCredentialEncryptionProperties properties =
                new FacebookCredentialEncryptionProperties();
        FacebookCredentialEncryptionService service =
                new FacebookCredentialEncryptionService(properties);

        assertThrows(IllegalStateException.class, () -> service.encrypt("page-token"));
    }

    @Test
    void attributeConverterEncryptsOnWriteAndSupportsLegacyRead() {
        FacebookCredentialEncryptionService encryptionService =
                new FacebookCredentialEncryptionService(properties());
        FacebookCredentialAttributeConverter converter =
                new FacebookCredentialAttributeConverter();
        ReflectionTestUtils.setField(converter, "encryptionService", encryptionService);

        String ciphertext = converter.convertToDatabaseColumn("user-token");

        assertEquals("user-token", converter.convertToEntityAttribute(ciphertext));
        assertEquals("legacy-token",
                converter.convertToEntityAttribute("legacy-token"));
    }

    private FacebookCredentialEncryptionProperties properties() {
        FacebookCredentialEncryptionProperties properties =
                new FacebookCredentialEncryptionProperties();
        HashMap<String, String> keys = new HashMap<>();
        keys.put("v1", Base64.getEncoder().encodeToString(new byte[32]));
        properties.setKeys(keys);
        return properties;
    }
}
