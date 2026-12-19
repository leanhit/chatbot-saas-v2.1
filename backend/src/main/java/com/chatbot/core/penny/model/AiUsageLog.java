package com.chatbot.core.penny.model;

import com.chatbot.shared.utils.DateUtils;
import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;
import lombok.Builder;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;
import com.chatbot.shared.model.BaseCreatedEntity;

/**
 * AI usage log — ghi nhận tenant/bot/request type/token/cost cho mỗi LLM call (Epic 3.1).
 */
@Entity
@Table(name = "ai_usage_logs",
    indexes = {
        @Index(name = "idx_ai_usage_tenant", columnList = "tenant_id"),
        @Index(name = "idx_ai_usage_bot", columnList = "bot_id"),
        @Index(name = "idx_ai_usage_created", columnList = "created_at")
    })
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AiUsageLog extends BaseCreatedEntity {

    @Id
    @Column(name = "id")
    private UUID id;

    @Column(name = "tenant_id", nullable = false)
    private Long tenantId;

    @Column(name = "bot_id", length = 64)
    private String botId;

    @Column(name = "request_type", nullable = false, length = 50)
    private String requestType; // e.g. GPT_CHAT, PENNY_LLM_FALLBACK, KB_SEARCH

    @Column(name = "model", length = 100)
    private String model;

    @Column(name = "prompt_tokens")
    private Integer promptTokens;

    @Column(name = "completion_tokens")
    private Integer completionTokens;

    @Column(name = "total_tokens")
    private Integer totalTokens;

    @Column(name = "cost_usd", precision = 12, scale = 6)
    private BigDecimal costUsd;

    @Column(name = "status", length = 20)
    @Builder.Default
    private String status = "SUCCESS"; // SUCCESS, FAILED

    @Column(name = "error_message", length = 500)
    private String errorMessage;

    @JsonFormat(pattern = DateUtils.STANDARD_JSON_FORMAT, timezone = DateUtils.STANDARD_TIMEZONE)
    @Column(name = "created_at", nullable = false, updatable = false)
    @Builder.Default
    private LocalDateTime createdAt = DateUtils.nowUtcLocalDateTime();
}
