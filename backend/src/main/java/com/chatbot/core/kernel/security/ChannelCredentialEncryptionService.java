package com.chatbot.core.kernel.security;

import com.chatbot.shared.utils.EncryptionUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class ChannelCredentialEncryptionService {

    private final String keyBase64;

    public ChannelCredentialEncryptionService(
            @Value("${marketplace.credential.encryption-key:}") String keyBase64) {
        this.keyBase64 = keyBase64 == null ? "" : keyBase64.trim();
    }

    public String encrypt(String plaintext) {
        if (plaintext == null || plaintext.isBlank()) return null;
        requireKey();
        return EncryptionUtils.encryptAES(plaintext, keyBase64);
    }

    public String decrypt(String ciphertext) {
        if (ciphertext == null || ciphertext.isBlank()) return null;
        requireKey();
        return EncryptionUtils.decryptAES(ciphertext, keyBase64);
    }

    private void requireKey() {
        if (keyBase64.isBlank()) {
            throw new IllegalStateException("Channel credential encryption key is not configured");
        }
        try {
            byte[] key = java.util.Base64.getDecoder().decode(keyBase64);
            if (key.length != 32) {
                throw new IllegalStateException("Channel credential encryption key must be 32 bytes");
            }
        } catch (IllegalArgumentException e) {
            throw new IllegalStateException("Channel credential encryption key is invalid");
        }
    }
}
