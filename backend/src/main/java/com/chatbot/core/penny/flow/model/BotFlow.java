package com.chatbot.core.penny.flow.model;

import com.chatbot.shared.utils.DateUtils;
import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.UUID;
import com.chatbot.shared.model.BaseCreatedEntity;

/**
 * BotFlow — chatbot flow graph (draft/published) cho một Penny bot (Epic 3.3).
 * Graph lưu dạng JSON typed (nodes + edges), không lưu Java class/script.
 */
@Entity
@Table(name = "bot_flows",
    indexes = {
        @Index(name = "idx_bot_flow_bot", columnList = "bot_id"),
        @Index(name = "idx_bot_flow_tenant", columnList = "tenant_id")
    })
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BotFlow extends BaseCreatedEntity {

    public enum Status { DRAFT, PUBLISHED }

    @Id
    @Column(name = "id")
    private UUID id;

    @Column(name = "bot_id", nullable = false)
    private UUID botId;

    @Column(name = "tenant_id", nullable = false)
    private Long tenantId;

    @Column(name = "name", nullable = false, length = 200)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    @Builder.Default
    private Status status = Status.DRAFT;

    /** Graph JSON draft (nodes + edges). */
    @Column(name = "draft_graph", columnDefinition = "TEXT")
    private String draftGraph;

    /** Version hiện tại đã publish (0 = chưa publish). */
    @Column(name = "current_version", nullable = false)
    @Builder.Default
    private int currentVersion = 0;

    @Column(name = "published_at")
    private LocalDateTime publishedAt;

    @Column(name = "published_by", length = 200)
    private String publishedBy;

    @JsonFormat(pattern = DateUtils.STANDARD_JSON_FORMAT, timezone = DateUtils.STANDARD_TIMEZONE)
    @Column(name = "created_at", nullable = false, updatable = false)
    @Builder.Default
    private LocalDateTime createdAt = DateUtils.nowUtcLocalDateTime();

    @JsonFormat(pattern = DateUtils.STANDARD_JSON_FORMAT, timezone = DateUtils.STANDARD_TIMEZONE)
    @Column(name = "updated_at", nullable = false)
    @Builder.Default
    private LocalDateTime updatedAt = DateUtils.nowUtcLocalDateTime();
}
