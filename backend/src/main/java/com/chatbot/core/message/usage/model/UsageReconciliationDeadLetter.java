package com.chatbot.core.message.usage.model;

import com.chatbot.shared.utils.DateUtils;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "usage_reconciliation_dead_letters")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UsageReconciliationDeadLetter {

    public enum Status { PENDING, RETRYING, FAILED, PROCESSED }

    @Id
    @Column(name = "id")
    private UUID id;

    @Column(name = "tenant_id")
    private Long tenantId;

    @Column(name = "period_start", nullable = false)
    private LocalDate periodStart;

    @Column(name = "event_type", length = 50)
    private String eventType;

    @Column(name = "attempts", nullable = false)
    @Builder.Default
    private Integer attempts = 0;

    @Column(name = "next_retry_at")
    private LocalDateTime nextRetryAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    @Builder.Default
    private Status status = Status.PENDING;

    @Column(name = "last_error", columnDefinition = "TEXT")
    private String lastError;

    @Column(name = "created_at", nullable = false, updatable = false)
    @Builder.Default
    private LocalDateTime createdAt = DateUtils.nowUtcLocalDateTime();

    @Column(name = "updated_at", nullable = false)
    @Builder.Default
    private LocalDateTime updatedAt = DateUtils.nowUtcLocalDateTime();
}
