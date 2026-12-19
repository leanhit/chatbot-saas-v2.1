package com.chatbot.core.message.usage.model;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "usage_events")
@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UsageEvent {

    @Id
    @Column(name = "id")
    private UUID id;

    @Column(name = "tenant_id", nullable = false)
    private Long tenantId;

    @Column(name = "conversation_id")
    private Long conversationId;

    @Column(name = "event_type", nullable = false, length = 50)
    private String eventType;

    @Column(name = "units", nullable = false)
    private Long units;

    @Column(name = "idempotency_key", nullable = false, length = 255)
    private String idempotencyKey;

    @Column(name = "occurred_at", nullable = false)
    private LocalDateTime occurredAt;

    @Column(name = "metadata", columnDefinition = "TEXT")
    private String metadata;
}
