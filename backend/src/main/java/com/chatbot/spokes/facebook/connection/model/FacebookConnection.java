package com.chatbot.spokes.facebook.connection.model;

import com.chatbot.core.kernel.tenant.BaseTenantEntity;
import com.chatbot.spokes.facebook.token.security.FacebookConnectionEncryptionMetadataListener;
import com.chatbot.spokes.facebook.token.security.FacebookCredentialAttributeConverter;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import lombok.EqualsAndHashCode;
import java.time.LocalDateTime;
import java.util.UUID;

@Getter
@Setter
@Entity
@EntityListeners(FacebookConnectionEncryptionMetadataListener.class)
@Table(name = "facebook_connection",
    uniqueConstraints = @UniqueConstraint(
        name = "uk_facebook_connection_tenant_page",
        columnNames = {"tenant_id", "page_id"}
    )
)
@EqualsAndHashCode(callSuper = true)
public class FacebookConnection extends BaseTenantEntity {
    
    @Id
    private UUID id;
    @Column(name = "bot_id")
    private String botId;
    @Column(name = "bot_name")
    private String botName;
    @Column(name = "owner_id")
    private String ownerId;
    @Column(name = "page_id")
    private String pageId;
    @Column(name = "fanpage_url")
    private String fanpageUrl;
    @Column(name = "page_access_token")
    @Convert(converter = FacebookCredentialAttributeConverter.class)
    private String pageAccessToken;
    
    @Column(name = "user_access_token")
    @Convert(converter = FacebookCredentialAttributeConverter.class)
    private String userAccessToken;

    @Column(name = "token_key_version")
    private String tokenKeyVersion;

    @Column(name = "token_encryption_rotated_at")
    private LocalDateTime tokenEncryptionRotatedAt;
    
    @Column(name = "token_updated_at")
    private LocalDateTime tokenUpdatedAt;
    
    @Column(name = "token_expires_at")
    private LocalDateTime tokenExpiresAt;
    
    @Column(name = "is_healthy")
    private Boolean isHealthy = true;
    
    @Column(name = "last_used_at")
    private LocalDateTime lastUsedAt;
    
    @Column(name = "last_health_check_at")
    private LocalDateTime lastHealthCheckAt;
    
    @Column(name = "health_check_failures")
    private Integer healthCheckFailures = 0;

    @Column(name = "fb_user_id")
    private String fbUserId;
    @Column(name = "is_enabled")
    private boolean isEnabled; // Trường mới
    @Column(name = "is_active")
    private boolean isActive;

    @Column(name = "deleted_at")
    private LocalDateTime deletedAt;

    @Column(name = "deleted_by")
    private String deletedBy;
    
    @Enumerated(EnumType.STRING)
    @Column(name = "chatbot_provider")
    private ChatbotProvider chatbotProvider = ChatbotProvider.PENNYBOT; // Mặc định là PENNYBOT


    
    @Column(name = "tenant_id")
    private Long tenantId;
    
    @Override
    public UUID getId() {
        return id;
    }
    
    @Override
    public Long getTenantId() {
        return tenantId;
    }
    
    @Override
    public void setTenantId(Long tenantId) {
        this.tenantId = tenantId;
    }
}