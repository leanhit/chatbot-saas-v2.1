package com.chatbot.spokes.facebook.token.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.HashMap;
import java.util.Map;

@ConfigurationProperties(prefix = "facebook.credential.encryption")
public class FacebookCredentialEncryptionProperties {

    private String currentKeyVersion = "v1";
    private Map<String, String> keys = new HashMap<>();

    public String getCurrentKeyVersion() {
        return currentKeyVersion;
    }

    public void setCurrentKeyVersion(String currentKeyVersion) {
        this.currentKeyVersion = currentKeyVersion;
    }

    public Map<String, String> getKeys() {
        return keys;
    }

    public void setKeys(Map<String, String> keys) {
        this.keys = keys;
    }
}
