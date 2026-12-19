package com.chatbot.core.routing.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;
import com.chatbot.shared.model.BaseEntity;

@Entity
@Table(name = "team_workload", indexes = {
    @Index(name = "idx_team_workload_tenant", columnList = "tenant_id"),
    @Index(name = "idx_team_workload_team", columnList = "team_id"),
    @Index(name = "idx_team_workload_status", columnList = "status")
})
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TeamWorkload extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "tenant_id", nullable = false)
    private Long tenantId;

    @Column(name = "team_id", nullable = false)
    private Long teamId;

    @Column(name = "active_conversations", nullable = false)
    @Builder.Default
    private Integer activeConversations = 0;

    @Column(name = "max_concurrent_conversations", nullable = false)
    @Builder.Default
    private Integer maxConcurrentConversations = 50;

    @Column(name = "total_conversations_today", nullable = false)
    @Builder.Default
    private Integer totalConversationsToday = 0;

    @Column(name = "total_conversations_this_week", nullable = false)
    @Builder.Default
    private Integer totalConversationsThisWeek = 0;

    @Column(name = "average_response_time_seconds")
    private Integer averageResponseTimeSeconds;

    @Column(name = "last_activity_at")
    private LocalDateTime lastActivityAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    @Builder.Default
    private TeamStatus status = TeamStatus.AVAILABLE;

    @Column(name = "priority_score")
    @Builder.Default
    private Integer priorityScore = 50;



    public enum TeamStatus {
        AVAILABLE,
        BUSY,
        OFFLINE
    }

    public boolean isAvailable() {
        return status == TeamStatus.AVAILABLE 
                && activeConversations < maxConcurrentConversations;
    }

    public double getWorkloadPercentage() {
        if (maxConcurrentConversations == 0) {
            return 0.0;
        }
        return (double) activeConversations / maxConcurrentConversations * 100;
    }
}
