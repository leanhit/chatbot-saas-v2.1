package com.chatbot.spokes.facebook.token.security;

import com.chatbot.spokes.facebook.connection.model.FacebookConnection;
import com.chatbot.shared.utils.DateUtils;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

@Component
public class FacebookConnectionEncryptionMetadataListener {

    @Autowired
    private FacebookCredentialEncryptionService encryptionService;

    @PrePersist
    @PreUpdate
    public void updateEncryptionMetadata(FacebookConnection connection) {
        if (connection.getPageAccessToken() == null
                && connection.getUserAccessToken() == null) {
            return;
        }
        String currentVersion = encryptionService.currentKeyVersion();
        if (!currentVersion.equals(connection.getTokenKeyVersion())) {
            connection.setTokenKeyVersion(currentVersion);
            connection.setTokenEncryptionRotatedAt(DateUtils.nowUtcLocalDateTime());
        } else if (connection.getTokenEncryptionRotatedAt() == null) {
            connection.setTokenEncryptionRotatedAt(DateUtils.nowUtcLocalDateTime());
        }
    }
}
