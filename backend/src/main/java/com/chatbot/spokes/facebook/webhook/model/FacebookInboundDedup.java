package com.chatbot.spokes.facebook.webhook.model;

import com.chatbot.shared.utils.DateUtils;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(
        name = "facebook_inbound_dedup",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_facebook_inbound_dedup_tenant_page_mid",
                columnNames = {"tenant_id", "page_id", "mid"}))
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FacebookInboundDedup {

    public enum Status { PROCESSING, PROCESSED, FAILED }

    @Id
    @Column(name = "id")
    private UUID id;

    @Column(name = "tenant_id", nullable = false)
    private Long tenantId;

    @Column(name = "page_id", nullable = false, length = 100)
    private String pageId;

    @Column(name = "mid", nullable = false, length = 255)
    private String mid;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    @Builder.Default
    private Status status = Status.PROCESSING;

    @Column(name = "attempts", nullable = false)
    @Builder.Default
    private Integer attempts = 1;

    @Column(name = "processing_token")
    private UUID processingToken;

    @Column(name = "lease_expires_at")
    private LocalDateTime leaseExpiresAt;

    @Column(name = "processed_at")
    private LocalDateTime processedAt;

    @Column(name = "failed_at")
    private LocalDateTime failedAt;

    @Column(name = "error_message", columnDefinition = "TEXT")
    private String errorMessage;

    @Column(name = "created_at", nullable = false, updatable = false)
    @Builder.Default
    private LocalDateTime createdAt = DateUtils.nowUtcLocalDateTime();

    @Column(name = "updated_at", nullable = false)
    @Builder.Default
    private LocalDateTime updatedAt = DateUtils.nowUtcLocalDateTime();
}
