package com.chatbot.core.tenant.model;

import com.chatbot.core.tenant.profile.model.TenantProfile;
import com.chatbot.core.tenant.professional.model.TenantProfessional;
import com.chatbot.shared.utils.DateUtils;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonManagedReference;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.SQLRestriction;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "tenants")
@SQLRestriction("is_deleted = false")
@AttributeOverrides({
    @AttributeOverride(name = "createdAt", column = @Column(name = "created_at", nullable = false)),
    @AttributeOverride(name = "updatedAt", column = @Column(name = "updated_at", nullable = false))
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@EntityListeners(TenantEntityListener.class)
public class Tenant extends com.chatbot.shared.model.BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "tenantkey", unique = true, nullable = false)
    private String tenantKey; // UUID for frontend

    @Column(nullable = false)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 50)
    @Builder.Default
    private TenantStatus status = TenantStatus.ACTIVE;
    
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 50)
    @Builder.Default
    private TenantVisibility visibility = TenantVisibility.PUBLIC;

    @Column(name = "expires_at")
    @JsonFormat(pattern = DateUtils.API_DATETIME_FORMAT, timezone = DateUtils.API_TIMEZONE)
    private LocalDateTime expiresAt;

    @Column(name = "current_package_id", length = 100)
    private String currentPackageId; // e.g., 'free', 'pro', 'business', 'enterprise'

    @Column(name = "package_activated_at")
    @JsonFormat(pattern = DateUtils.API_DATETIME_FORMAT, timezone = DateUtils.API_TIMEZONE)
    private LocalDateTime packageActivatedAt;

    @Column(name = "created_by")
    private String createdBy;

    @Column(name = "updated_by")
    private String updatedBy;

    @Column(name = "is_deleted", nullable = false)
    @Builder.Default
    private Boolean isDeleted = false;

    @Column(name = "purged_at")
    @JsonFormat(pattern = DateUtils.API_DATETIME_FORMAT, timezone = DateUtils.API_TIMEZONE)
    private LocalDateTime purgedAt;

    @PrePersist
    void prePersist() {
        // Generate tenantKey if not set
        if (tenantKey == null || tenantKey.isBlank()) {
            tenantKey = UUID.randomUUID().toString();
        }
        if (createdBy == null) {
            createdBy = currentUser();
        }
        updatedBy = currentUser();
    }

    @PreUpdate
    void preUpdate() {
        updatedBy = currentUser();
    }

    private static String currentUser() {
        var auth = org.springframework.security.core.context.SecurityContextHolder
                .getContext().getAuthentication();
        if (auth != null && auth.isAuthenticated()
                && !"anonymousUser".equals(auth.getName())) {
            return auth.getName();
        }
        return "system";
    }

    public void softDelete() {
        this.isDeleted = true;
    }

    public void restore() {
        this.isDeleted = false;
    }

    public boolean isDeleted() {
        return Boolean.TRUE.equals(isDeleted);
    }
    
    @OneToOne(mappedBy = "tenant", cascade = CascadeType.ALL, orphanRemoval = true)
    @JsonManagedReference(value = "tenant-profile")
    private TenantProfile profile;

    @OneToOne(mappedBy = "tenant", cascade = CascadeType.ALL, orphanRemoval = true)
    @JsonManagedReference(value = "tenant-professional")
    private TenantProfessional professional;

    // Các phương thức prePersist và preUpdate vẫn giữ nguyên vì cần xử lý logic đặc biệt
}
