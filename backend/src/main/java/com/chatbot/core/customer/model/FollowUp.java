package com.chatbot.core.customer.model;

import com.chatbot.core.kernel.tenant.BaseTenantEntity;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Follow-up task gắn với CustomerProfile — tenant-scoped, soft-delete.
 *
 * Timezone contract: {@code dueAt} và mọi timestamp đều lưu/so sánh theo UTC
 * (xem {@code DateUtils.nowUtcLocalDateTime()}). Frontend chịu trách nhiệm
 * convert sang giờ địa phương khi hiển thị.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Entity
@Table(name = "follow_ups",
        indexes = {
                @Index(name = "idx_follow_up_tenant_status_due", columnList = "tenant_id, status, due_at"),
                @Index(name = "idx_follow_up_customer", columnList = "customer_profile_id")
        })
@EqualsAndHashCode(callSuper = true)
public class FollowUp extends BaseTenantEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "customer_profile_id", nullable = false)
    private Long customerProfileId;

    @Column(nullable = false, length = 300)
    private String title;

    @Column(length = 2000)
    private String note;

    /** Hạn xử lý — UTC LocalDateTime. */
    @Column(name = "due_at", nullable = false)
    private LocalDateTime dueAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private FollowUpStatus status = FollowUpStatus.OPEN;

    /** Agent được giao (tham chiếu agents.id, cùng tenant). Null = chưa giao. */
    @Column(name = "assigned_agent_id")
    private Long assignedAgentId;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @Column(name = "completed_by", length = 255)
    private String completedBy;

    /**
     * Thời điểm reminder đã gửi — dùng để chống gửi trùng.
     * Null = chưa nhắc. Scheduler claim bằng conditional update.
     */
    @Column(name = "reminder_sent_at")
    private LocalDateTime reminderSentAt;

    @Override
    public Long getId() {
        return id;
    }
}
