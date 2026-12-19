package com.chatbot.core.message.usage.model;

import jakarta.persistence.*;
import lombok.*;

import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "usage_daily_aggregates")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@IdClass(UsageDailyAggregate.Key.class)
public class UsageDailyAggregate {

    @Id
    @Column(name = "tenant_id")
    private Long tenantId;

    @Id
    @Column(name = "period_start")
    private LocalDate periodStart;

    @Id
    @Column(name = "event_type")
    private String eventType;

    @Column(name = "units", nullable = false)
    private Long units;

    @Column(name = "event_count", nullable = false)
    private Long eventCount;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @EqualsAndHashCode
    public static class Key implements Serializable {
        private Long tenantId;
        private LocalDate periodStart;
        private String eventType;
    }
}
