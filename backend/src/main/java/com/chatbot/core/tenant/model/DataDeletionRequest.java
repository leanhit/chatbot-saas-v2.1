package com.chatbot.core.tenant.model;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;
import com.chatbot.shared.model.BaseEntity;

/**
 * GDPR data deletion request (Phase 6).
 * Tenant-scoped; stored in tenant DB. Processing anonymizes
 * PII and soft-deletes tenant data across module databases.
 */
@Entity
@Table(name = "data_deletion_requests")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DataDeletionRequest extends BaseEntity {

    public enum Status { PENDING, PROCESSING, COMPLETED, CANCELLED, FAILED }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "tenant_id", nullable = false)
    private Long tenantId;

    @Column(name = "tenant_key")
    private String tenantKey;

    @Column(name = "requested_by", nullable = false)
    private String requestedBy;

    @Column(name = "reason", columnDefinition = "TEXT")
    private String reason;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private Status status;

    @Column(name = "scheduled_at")
    private LocalDateTime scheduledAt;

    @Column(name = "processed_at")
    private LocalDateTime processedAt;

    @Column(name = "processed_by")
    private String processedBy;

    @Column(name = "result_summary", columnDefinition = "TEXT")
    private String resultSummary;


}
