package com.chatbot.core.penny.flow.model;

import com.chatbot.shared.utils.DateUtils;
import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.UUID;
import com.chatbot.shared.model.BaseCreatedEntity;

/**
 * BotFlowVersion — snapshot mỗi lần publish/rollback (Epic 3.3).
 */
@Entity
@Table(name = "bot_flow_versions",
    indexes = {
        @Index(name = "idx_bot_flow_version_flow", columnList = "flow_id")
    })
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BotFlowVersion extends BaseCreatedEntity {

    public enum Action { PUBLISH, ROLLBACK }

    @Id
    @Column(name = "id")
    private UUID id;

    @Column(name = "flow_id", nullable = false)
    private UUID flowId;

    @Column(name = "version", nullable = false)
    private int version;

    @Column(name = "graph_json", nullable = false, columnDefinition = "TEXT")
    private String graphJson;

    @Enumerated(EnumType.STRING)
    @Column(name = "action", nullable = false, length = 20)
    private Action action;

    @Column(name = "published_by", length = 200)
    private String publishedBy;

    @JsonFormat(pattern = DateUtils.STANDARD_JSON_FORMAT, timezone = DateUtils.STANDARD_TIMEZONE)
    @Column(name = "created_at", nullable = false, updatable = false)
    @Builder.Default
    private LocalDateTime createdAt = DateUtils.nowUtcLocalDateTime();
}
