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
@Table(name = "agent_workload", indexes = {
    @Index(name = "idx_agent_workload_tenant", columnList = "tenant_id"),
    @Index(name = "idx_agent_workload_agent", columnList = "agent_id"),
    @Index(name = "idx_agent_workload_team", columnList = "team_id"),
    @Index(name = "idx_agent_workload_status", columnList = "status")
})
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AgentWorkload extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "tenant_id", nullable = false)
    private Long tenantId;

    @Column(name = "agent_id", nullable = false)
    private Long agentId;

    @Column(name = "team_id")
    private Long teamId;

    @Column(name = "active_conversations", nullable = false)
    @Builder.Default
    private Integer activeConversations = 0;

    @Column(name = "max_concurrent_conversations", nullable = false)
    @Builder.Default
    private Integer maxConcurrentConversations = 10;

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
    private AgentStatus status = AgentStatus.AVAILABLE;

    @Column(name = "priority_score")
    @Builder.Default
    private Integer priorityScore = 50;



    public enum AgentStatus {
        AVAILABLE,
        BUSY,
        OFFLINE,
        AWAY
    }

    public boolean isAvailable() {
        return status == AgentStatus.AVAILABLE 
                && activeConversations < maxConcurrentConversations;
    }

    public double getWorkloadPercentage() {
        if (maxConcurrentConversations == 0) {
            return 0.0;
        }
        return (double) activeConversations / maxConcurrentConversations * 100;
    }
}
