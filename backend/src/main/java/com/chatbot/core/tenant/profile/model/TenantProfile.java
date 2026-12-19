package com.chatbot.core.tenant.profile.model;

import com.chatbot.core.tenant.model.Tenant;
import com.fasterxml.jackson.annotation.JsonBackReference;
import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;
import com.chatbot.shared.utils.DateUtils;
import com.chatbot.shared.model.BaseEntity;

@Entity
@Table(
    name = "tenant_profiles",
    indexes = {
        @Index(name = "idx_tenant_profile_tenant", columnList = "tenant_id")
    }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TenantProfile extends BaseEntity {

    /**
     * Dùng chung ID với Tenant (giống UserInfo ↔ Auth)
     */
    @Id
    private Long id;

    @OneToOne(fetch = FetchType.LAZY)
    @MapsId
    @JoinColumn(name = "tenant_id", nullable = false)
    @JsonBackReference(value = "tenant-profile")
    private Tenant tenant;

    // ===== Mô tả / hiển thị =====
    @Column(length = 1000)
    private String description;

    // ===== Business Information =====
    @Column(length = 100)
    private String industry;

    @Column(length = 50)
    private String plan;

    @Column(name = "company_size", length = 50)
    private String companySize;

    // ===== Thông tin pháp lý =====
    @Column(name = "legal_name")
    private String legalName;

    @Column(name = "tax_code")
    private String taxCode;

    // ===== Thông tin liên hệ =====
    @Column(name = "contact_email")
    private String contactEmail;

    @Column(name = "contact_phone")
    private String contactPhone;
    
    @Column(length = 255)
    private String website;

    // ===== Branding / White-label =====
    @Column(name = "logo_url")
    private String logoUrl;
    @Column(name = "favicon_url")
    private String faviconUrl;

    @Column(name = "primary_color", length = 50)
    private String primaryColor; // #RRGGBB






}
