package com.chatbot.shared.utils;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;

public class EncryptionUtils {

    private static final String AES_GCM_ALGORITHM = "AES/GCM/NoPadding";
    private static final String AES_CBC_ALGORITHM = "AES/CBC/PKCS5Padding";
    private static final String AES_GCM_PREFIX = "v2:";
    private static final int AES_KEY_SIZE = 256;
    private static final int SALT_SIZE = 16;
    private static final int GCM_NONCE_SIZE = 12;
    private static final int GCM_TAG_SIZE_BITS = 128;
    private static final int CBC_IV_SIZE = 16;
    private static final byte[] AES_GCM_AAD = AES_GCM_PREFIX.getBytes(StandardCharsets.UTF_8);

    public static String generateAESKey() {
        try {
            KeyGenerator keyGenerator = KeyGenerator.getInstance("AES");
            keyGenerator.init(AES_KEY_SIZE);
            SecretKey secretKey = keyGenerator.generateKey();
            return Base64.getEncoder().encodeToString(secretKey.getEncoded());
        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException("Failed to generate AES key", e);
        }
    }

    public static String encryptAES(String plaintext, String keyBase64) {
        try {
            SecretKeySpec secretKey = aesKey(keyBase64);
            byte[] nonce = new byte[GCM_NONCE_SIZE];
            new SecureRandom().nextBytes(nonce);
            Cipher cipher = Cipher.getInstance(AES_GCM_ALGORITHM);
            cipher.init(Cipher.ENCRYPT_MODE, secretKey, new GCMParameterSpec(GCM_TAG_SIZE_BITS, nonce));
            cipher.updateAAD(AES_GCM_AAD);
            byte[] ciphertext = cipher.doFinal(plaintext.getBytes(StandardCharsets.UTF_8));
            byte[] encrypted = new byte[nonce.length + ciphertext.length];
            System.arraycopy(nonce, 0, encrypted, 0, nonce.length);
            System.arraycopy(ciphertext, 0, encrypted, nonce.length, ciphertext.length);
            return AES_GCM_PREFIX + Base64.getEncoder().encodeToString(encrypted);
        } catch (Exception e) {
            throw new RuntimeException("Failed to encrypt data", e);
        }
    }

    public static String decryptAES(String encryptedBase64, String keyBase64) {
        try {
            SecretKeySpec secretKey = aesKey(keyBase64);
            if (encryptedBase64.startsWith(AES_GCM_PREFIX)) {
                byte[] encrypted = Base64.getDecoder().decode(encryptedBase64.substring(AES_GCM_PREFIX.length()));
                if (encrypted.length < GCM_NONCE_SIZE + GCM_TAG_SIZE_BITS / 8) {
                    throw new IllegalArgumentException("Invalid AES-GCM ciphertext");
                }
                byte[] nonce = java.util.Arrays.copyOfRange(encrypted, 0, GCM_NONCE_SIZE);
                byte[] ciphertext = java.util.Arrays.copyOfRange(encrypted, GCM_NONCE_SIZE, encrypted.length);
                Cipher cipher = Cipher.getInstance(AES_GCM_ALGORITHM);
                cipher.init(Cipher.DECRYPT_MODE, secretKey, new GCMParameterSpec(GCM_TAG_SIZE_BITS, nonce));
                cipher.updateAAD(AES_GCM_AAD);
                return new String(cipher.doFinal(ciphertext), StandardCharsets.UTF_8);
            }

            byte[] encrypted = Base64.getDecoder().decode(encryptedBase64);
            if (encrypted.length <= CBC_IV_SIZE) {
                throw new IllegalArgumentException("Invalid legacy AES ciphertext");
            }
            byte[] iv = java.util.Arrays.copyOfRange(encrypted, 0, CBC_IV_SIZE);
            byte[] ciphertext = java.util.Arrays.copyOfRange(encrypted, CBC_IV_SIZE, encrypted.length);
            Cipher cipher = Cipher.getInstance(AES_CBC_ALGORITHM);
            cipher.init(Cipher.DECRYPT_MODE, secretKey, new IvParameterSpec(iv));
            return new String(cipher.doFinal(ciphertext), StandardCharsets.UTF_8);
        } catch (Exception e) {
            throw new RuntimeException("Failed to decrypt data", e);
        }
    }

    @Deprecated(forRemoval = true)
    public static String encryptAESECB(String plaintext, String keyBase64) {
        throw new UnsupportedOperationException("AES-ECB is disabled; use encryptAES");
    }

    @Deprecated(forRemoval = true)
    public static String decryptAESECB(String encryptedBase64, String keyBase64) {
        throw new UnsupportedOperationException("AES-ECB is disabled");
    }

    @Deprecated(forRemoval = true)
    public static String encryptPassword(String password, String salt) {
        throw new UnsupportedOperationException("Password hashing must use the configured password encoder");
    }

    @Deprecated(forRemoval = true)
    public static boolean verifyPassword(String password, String salt, String encryptedPassword) {
        throw new UnsupportedOperationException("Password verification must use the configured password encoder");
    }

    public static String generateSalt() {
        byte[] salt = new byte[SALT_SIZE];
        new SecureRandom().nextBytes(salt);
        return Base64.getEncoder().encodeToString(salt);
    }

    public static String generateRandomString(int length) {
        SecureRandom random = new SecureRandom();
        byte[] bytes = new byte[length];
        random.nextBytes(bytes);
        return Base64.getEncoder().encodeToString(bytes).substring(0, length);
    }

    public static String generateUUID() {
        return java.util.UUID.randomUUID().toString();
    }

    public static String hashSHA256(String input) {
        try {
            java.security.MessageDigest digest = java.security.MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(input.getBytes(StandardCharsets.UTF_8));
            return Base64.getEncoder().encodeToString(hash);
        } catch (Exception e) {
            throw new RuntimeException("Failed to hash data", e);
        }
    }

    public static String hashSHA512(String input) {
        try {
            java.security.MessageDigest digest = java.security.MessageDigest.getInstance("SHA-512");
            byte[] hash = digest.digest(input.getBytes(StandardCharsets.UTF_8));
            return Base64.getEncoder().encodeToString(hash);
        } catch (Exception e) {
            throw new RuntimeException("Failed to hash data", e);
        }
    }

    @Deprecated(forRemoval = true)
    public static String hashMD5(String input) {
        throw new UnsupportedOperationException("MD5 is disabled");
    }

    public static boolean verifySHA256(String input, String hash) {
        return MessageDigest.isEqual(hashSHA256(input).getBytes(StandardCharsets.US_ASCII),
                hash == null ? new byte[0] : hash.getBytes(StandardCharsets.US_ASCII));
    }

    public static boolean verifySHA512(String input, String hash) {
        return MessageDigest.isEqual(hashSHA512(input).getBytes(StandardCharsets.US_ASCII),
                hash == null ? new byte[0] : hash.getBytes(StandardCharsets.US_ASCII));
    }

    @Deprecated(forRemoval = true)
    public static boolean verifyMD5(String input, String hash) {
        throw new UnsupportedOperationException("MD5 is disabled");
    }

    public static String encodeBase64(String input) {
        if (StringUtils.isEmpty(input)) return null;
        return Base64.getEncoder().encodeToString(input.getBytes(StandardCharsets.UTF_8));
    }

    public static String decodeBase64(String encoded) {
        if (StringUtils.isEmpty(encoded)) return null;
        try {
            byte[] decoded = Base64.getDecoder().decode(encoded);
            return new String(decoded, StandardCharsets.UTF_8);
        } catch (Exception e) {
            throw new RuntimeException("Failed to decode base64", e);
        }
    }

    public static String encodeBase64Url(String input) {
        if (StringUtils.isEmpty(input)) return null;
        return Base64.getUrlEncoder().encodeToString(input.getBytes(StandardCharsets.UTF_8));
    }

    public static String decodeBase64Url(String encoded) {
        if (StringUtils.isEmpty(encoded)) return null;
        try {
            byte[] decoded = Base64.getUrlDecoder().decode(encoded);
            return new String(decoded, StandardCharsets.UTF_8);
        } catch (Exception e) {
            throw new RuntimeException("Failed to decode base64 URL", e);
        }
    }

    @Deprecated(forRemoval = true)
    public static String xorEncrypt(String plaintext, String key) {
        throw new UnsupportedOperationException("XOR obfuscation is disabled");
    }

    @Deprecated(forRemoval = true)
    public static String xorDecrypt(String encrypted, String key) {
        throw new UnsupportedOperationException("XOR obfuscation is disabled");
    }

    @Deprecated(forRemoval = true)
    public static String caesarCipher(String text, int shift) {
        throw new UnsupportedOperationException("Caesar cipher is disabled");
    }

    @Deprecated(forRemoval = true)
    public static String caesarDecrypt(String encrypted, int shift) {
        throw new UnsupportedOperationException("Caesar cipher is disabled");
    }

    @Deprecated(forRemoval = true)
    public static String reverseString(String input) {
        throw new UnsupportedOperationException("Reversal is not encryption");
    }

    public static String maskString(String input, int visibleChars) {
        if (StringUtils.isEmpty(input) || input.length() <= visibleChars) {
            return input;
        }
        
        String visible = input.substring(0, visibleChars);
        String masked = "*".repeat(input.length() - visibleChars);
        return visible + masked;
    }

    public static String maskEmail(String email) {
        if (StringUtils.isEmpty(email) || !email.contains("@")) return email;
        
        String[] parts = email.split("@");
        String username = parts[0];
        String domain = parts[1];
        
        if (username.length() <= 2) {
            return username + "@" + domain;
        }
        
        String maskedUsername = username.substring(0, 2) + "*".repeat(username.length() - 2);
        return maskedUsername + "@" + domain;
    }

    public static String maskPhone(String phone) {
        if (StringUtils.isEmpty(phone)) return phone;
        
        String cleanPhone = phone.replaceAll("[^0-9+]", "");
        if (cleanPhone.length() <= 4) return phone;
        
        return cleanPhone.substring(0, 4) + "*".repeat(cleanPhone.length() - 4);
    }

    public static String maskCreditCard(String cardNumber) {
        if (StringUtils.isEmpty(cardNumber)) return cardNumber;
        
        String cleanNumber = cardNumber.replaceAll("[\\s-]", "");
        if (cleanNumber.length() <= 4) return cardNumber;
        if (cleanNumber.length() <= 8) {
            return "*".repeat(cleanNumber.length() - 4) + cleanNumber.substring(cleanNumber.length() - 4);
        }
        return cleanNumber.substring(0, 4) + "*".repeat(cleanNumber.length() - 8)
                + cleanNumber.substring(cleanNumber.length() - 4);
    }

    private static SecretKeySpec aesKey(String keyBase64) {
        byte[] keyBytes = Base64.getDecoder().decode(keyBase64);
        if (keyBytes.length != 16 && keyBytes.length != 24 && keyBytes.length != 32) {
            throw new IllegalArgumentException("AES key must be 16, 24, or 32 bytes");
        }
        return new SecretKeySpec(keyBytes, "AES");
    }

    public static boolean isBase64(String input) {
        if (StringUtils.isEmpty(input)) return false;
        try {
            Base64.getDecoder().decode(input);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    public static boolean isHex(String input) {
        if (StringUtils.isEmpty(input)) return false;
        return input.matches("^[0-9a-fA-F]+$");
    }

    public static String bytesToHex(byte[] bytes) {
        StringBuilder result = new StringBuilder();
        for (byte b : bytes) {
            result.append(String.format("%02x", b));
        }
        return result.toString();
    }

    public static byte[] hexToBytes(String hex) {
        int len = hex.length();
        byte[] data = new byte[len / 2];
        for (int i = 0; i < len; i += 2) {
            data[i / 2] = (byte) ((Character.digit(hex.charAt(i), 16) << 4)
                                 + Character.digit(hex.charAt(i+1), 16));
        }
        return data;
    }

    public static String generateSecureToken() {
        SecureRandom random = new SecureRandom();
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    public static String generateApiKey() {
        return "sk-" + generateSecureToken().substring(0, 32);
    }

    public static boolean isValidApiKey(String apiKey) {
        return StringUtils.isNotEmpty(apiKey) && 
               apiKey.startsWith("sk-") && 
               apiKey.length() == 35;
    }
}
