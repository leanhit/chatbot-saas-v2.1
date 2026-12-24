package com.chatbot.shared.utils;

import org.junit.jupiter.api.Test;

import javax.crypto.Cipher;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

import static org.junit.jupiter.api.Assertions.*;

class EncryptionUtilsSecurityTest {

    private static final String KEY = Base64.getEncoder().encodeToString(new byte[32]);

    @Test
    void encryptsWithAuthenticatedVersionedFormatAndDetectsTampering() {
        String ciphertext = EncryptionUtils.encryptAES("credential", KEY);

        assertTrue(ciphertext.startsWith("v2:"));
        assertEquals("credential", EncryptionUtils.decryptAES(ciphertext, KEY));

        char replacement = ciphertext.charAt(ciphertext.length() - 1) == 'A' ? 'B' : 'A';
        String tampered = ciphertext.substring(0, ciphertext.length() - 1) + replacement;
        assertThrows(RuntimeException.class, () -> EncryptionUtils.decryptAES(tampered, KEY));
    }

    @Test
    void decryptsLegacyCbcCiphertextForCredentialMigration() throws Exception {
        byte[] iv = new byte[16];
        Cipher cipher = Cipher.getInstance("AES/CBC/PKCS5Padding");
        cipher.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(new byte[32], "AES"), new IvParameterSpec(iv));
        byte[] ciphertext = cipher.doFinal("legacy-credential".getBytes(StandardCharsets.UTF_8));
        byte[] legacy = new byte[iv.length + ciphertext.length];
        System.arraycopy(iv, 0, legacy, 0, iv.length);
        System.arraycopy(ciphertext, 0, legacy, iv.length, ciphertext.length);

        assertEquals("legacy-credential",
                EncryptionUtils.decryptAES(Base64.getEncoder().encodeToString(legacy), KEY));
    }

    @Test
    void verifiesDigestsConstantTimeAndMasksShortCardNumbersSafely() {
        String hash = EncryptionUtils.hashSHA256("value");
        assertTrue(EncryptionUtils.verifySHA256("value", hash));
        assertFalse(EncryptionUtils.verifySHA256("other", hash));
        assertEquals("*2345", EncryptionUtils.maskCreditCard("12345"));
        assertEquals("****5678", EncryptionUtils.maskCreditCard("12345678"));
    }

    @Test
    void disablesLegacyObfuscationAndPasswordHelpers() {
        assertThrows(UnsupportedOperationException.class, () -> EncryptionUtils.encryptAESECB("x", KEY));
        assertThrows(UnsupportedOperationException.class, () -> EncryptionUtils.hashMD5("x"));
        assertThrows(UnsupportedOperationException.class, () -> EncryptionUtils.encryptPassword("x", "salt"));
        assertThrows(UnsupportedOperationException.class, () -> EncryptionUtils.xorEncrypt("x", "key"));
    }
}
