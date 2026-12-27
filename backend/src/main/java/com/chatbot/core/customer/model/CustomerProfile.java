package com.chatbot.core.customer.model;

import com.chatbot.core.kernel.tenant.BaseTenantEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;
import lombok.Builder;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Customer Profile entity for managing customer information and analytics
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Entity
@Table(name = "customer_profiles",
    uniqueConstraints = @UniqueConstraint(
        name = "uk_customer_profile_tenant_external",
        columnNames = {"tenant_id", "externalId"}))
@EqualsAndHashCode(callSuper = true)
public class CustomerProfile extends BaseTenantEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "externalId", nullable = false)
    private String externalId;

    @Column(nullable = false)
    private String name;

    @Column
    private String email;

    @Column
    private String phone;

    @Column
    private String avatarUrl;

    @Enumerated(EnumType.STRING)
    private CustomerStatus status;

    @Enumerated(EnumType.STRING)
    private CustomerTier tier;

    @Enumerated(EnumType.STRING)
    @Column(name = "pipeline_stage", nullable = false, length = 32)
    @Builder.Default
    private CustomerPipelineStage pipelineStage = CustomerPipelineStage.NEW;

    @Version
    @Column(nullable = false)
    @Builder.Default
    private Long version = 0L;

    @Column(name = "first_contact_at")
    private LocalDateTime firstContactAt;

    @Column(name = "last_contact_at")
    private LocalDateTime lastContactAt;

    @Column(name = "total_conversations")
    private Integer totalConversations;

    @Column(name = "total_messages")
    private Integer totalMessages;

    @Column(name = "avg_response_time_seconds")
    private Integer avgResponseTimeSeconds;

    @Column(name = "satisfaction_score")
    private Double satisfactionScore;

    @JdbcTypeCode(SqlTypes.JSON)
    private Map<String, Object> customAttributes;

    @JdbcTypeCode(SqlTypes.JSON)
    private Map<String, Object> tags;

    /** Customer tags chuẩn (CRM-lite) — quan hệ N-N qua customer_profile_tags */
    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(name = "customer_profile_tags",
            joinColumns = @JoinColumn(name = "customer_profile_id"),
            inverseJoinColumns = @JoinColumn(name = "customer_tag_id"))
    @Builder.Default
    private Set<CustomerTag> customerTags = new HashSet<>();

    @Column(name = "preferred_language")
    private String preferredLanguage;

    @Column(name = "timezone")
    private String timezone;

    @Column(name = "is_blocked")
    private Boolean isBlocked;

    @Column(name = "blocked_reason")
    private String blockedReason;

    @Column(name = "blocked_at")
    private LocalDateTime blockedAt;

    @Override
    public Long getId() {
        return id;
    }

    public enum CustomerStatus {
        ACTIVE, INACTIVE, BLOCKED, CHURNED
    }

    public enum CustomerTier {
        FREE, BASIC, PREMIUM, ENTERPRISE
    }
}
