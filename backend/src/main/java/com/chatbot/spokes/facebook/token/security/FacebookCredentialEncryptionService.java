package com.chatbot.spokes.facebook.token.security;

import org.springframework.stereotype.Service;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;

@Service
public class FacebookCredentialEncryptionService {

    private static final String CIPHERTEXT_PREFIX = "fbenc:";
    private static final int NONCE_LENGTH = 12;
    private static final int TAG_LENGTH_BITS = 128;
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final FacebookCredentialEncryptionProperties properties;

    public FacebookCredentialEncryptionService(FacebookCredentialEncryptionProperties properties) {
        this.properties = properties;
    }

    public String encrypt(String plaintext) {
        if (plaintext == null || plaintext.isBlank()) {
            return plaintext;
        }

        String version = requireCurrentVersion();
        byte[] key = requireKey(version);
        byte[] nonce = new byte[NONCE_LENGTH];
        SECURE_RANDOM.nextBytes(nonce);
        String prefix = CIPHERTEXT_PREFIX + version + ":";
        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(key, "AES"),
                    new GCMParameterSpec(TAG_LENGTH_BITS, nonce));
            cipher.updateAAD(prefix.getBytes(StandardCharsets.UTF_8));
            byte[] encrypted = cipher.doFinal(plaintext.getBytes(StandardCharsets.UTF_8));
            byte[] payload = new byte[nonce.length + encrypted.length];
            System.arraycopy(nonce, 0, payload, 0, nonce.length);
            System.arraycopy(encrypted, 0, payload, nonce.length, encrypted.length);
            return prefix + Base64.getEncoder().encodeToString(payload);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Could not encrypt Facebook credential", e);
        } finally {
            Arrays.fill(key, (byte) 0);
        }
    }

    public String decrypt(String value) {
        if (value == null || value.isBlank()) {
            return value;
        }
        if (!value.startsWith(CIPHERTEXT_PREFIX)) {
            return value;
        }

        int versionEnd = value.indexOf(':', CIPHERTEXT_PREFIX.length());
        if (versionEnd < 0) {
            throw new IllegalStateException("Facebook credential ciphertext has an invalid version");
        }
        String version = value.substring(CIPHERTEXT_PREFIX.length(), versionEnd);
        String prefix = value.substring(0, versionEnd + 1);
        byte[] payload;
        try {
            payload = Base64.getDecoder().decode(value.substring(versionEnd + 1));
        } catch (IllegalArgumentException e) {
            throw new IllegalStateException("Facebook credential ciphertext is invalid", e);
        }
        if (payload.length <= NONCE_LENGTH) {
            throw new IllegalStateException("Facebook credential ciphertext is truncated");
        }

        byte[] key = requireKey(version);
        try {
            byte[] nonce = Arrays.copyOfRange(payload, 0, NONCE_LENGTH);
            byte[] encrypted = Arrays.copyOfRange(payload, NONCE_LENGTH, payload.length);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, new SecretKeySpec(key, "AES"),
                    new GCMParameterSpec(TAG_LENGTH_BITS, nonce));
            cipher.updateAAD(prefix.getBytes(StandardCharsets.UTF_8));
            return new String(cipher.doFinal(encrypted), StandardCharsets.UTF_8);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Could not decrypt Facebook credential", e);
        } finally {
            Arrays.fill(key, (byte) 0);
        }
    }

    public String rotate(String value) {
        return encrypt(decrypt(value));
    }

    public String currentKeyVersion() {
        return requireCurrentVersion();
    }

    public void validateCurrentKey() {
        byte[] key = requireKey(requireCurrentVersion());
        Arrays.fill(key, (byte) 0);
    }

    private String requireCurrentVersion() {
        String version = properties.getCurrentKeyVersion();
        if (version == null || !version.matches("[A-Za-z0-9_-]{1,32}")) {
            throw new IllegalStateException("Facebook credential encryption key version is invalid");
        }
        return version;
    }

    private byte[] requireKey(String version) {
        String encodedKey = properties.getKeys() == null
                ? null : properties.getKeys().get(version);
        if (encodedKey == null || encodedKey.isBlank()) {
            throw new IllegalStateException(
                    "Facebook credential encryption key is not configured for version " + version);
        }

        byte[] key;
        try {
            key = Base64.getDecoder().decode(encodedKey.trim());
        } catch (IllegalArgumentException e) {
            throw new IllegalStateException("Facebook credential encryption key is invalid", e);
        }
        if (key.length != 32) {
            Arrays.fill(key, (byte) 0);
            throw new IllegalStateException("Facebook credential encryption key must be 32 bytes");
        }
        return key;
    }
}
