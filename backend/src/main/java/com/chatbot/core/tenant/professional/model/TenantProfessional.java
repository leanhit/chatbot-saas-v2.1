package com.chatbot.core.tenant.professional.model;

import com.chatbot.core.tenant.model.Tenant;
import com.fasterxml.jackson.annotation.JsonBackReference;
import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;
import com.chatbot.shared.utils.DateUtils;
import com.chatbot.shared.model.BaseEntity;

@Entity
@Table(
    name = "tenant_professional_profiles",
    indexes = {
        @Index(name = "idx_tenant_professional_tenant", columnList = "tenant_id")
    }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TenantProfessional extends BaseEntity {

    /**
     * Dùng chung ID với Tenant (giống UserInfo ↔ Auth)
     */
    @Id
    private Long id;

    @OneToOne(fetch = FetchType.LAZY)
    @MapsId
    @JoinColumn(name = "tenant_id", nullable = false)
    @JsonBackReference(value = "tenant-professional")
    private Tenant tenant;

    // ===== Professional Information =====
    @Column(name = "job_title")
    private String jobTitle;

    @Column(name = "department")
    private String department;

    @Column(length = 200)
    private String company;

    @Column(name = "linkedin_url")
    private String linkedinUrl;

    @Column(name = "website")
    private String website;

    @Column(name = "location")
    private String location;

    @Column(name = "skills", columnDefinition = "TEXT")
    private String skills;

    @Column(name = "experience", columnDefinition = "TEXT")
    private String experience;

    @Column(name = "education", columnDefinition = "TEXT")
    private String education;

    @Column(name = "certifications", columnDefinition = "TEXT")
    private String certifications;

    @Column(name = "languages")
    private String languages;

    @Column(name = "availability")
    private String availability;

    @Column(name = "hourly_rate", length = 100)
    private String hourlyRate;

    @Column(name = "portfolio_url")
    private String portfolioUrl;






}
