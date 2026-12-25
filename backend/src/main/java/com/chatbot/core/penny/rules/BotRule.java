package com.chatbot.core.penny.rules;

import com.chatbot.shared.utils.DateUtils;
import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;
import com.chatbot.shared.model.BaseEntity;

/**
 * Bot Rule Entity - Định nghĩa rule tùy chỉnh cho bot
 */
@Slf4j
@Entity
@Table(name = "penny_bot_rules")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BotRule extends BaseEntity {

    @Id
    @Column(name = "id")
    private UUID id;

    @Column(name = "bot_id", nullable = false)
    private UUID botId;

    @Column(name = "name", nullable = false)
    private String name;

    @Column(name = "description")
    private String description;

    @Column(name = "condition", nullable = false, columnDefinition = "TEXT")
    private String condition; // JSON expression for rule condition

    @Column(name = "action", nullable = false, columnDefinition = "TEXT")
    private String action; // JSON response template

    @Column(name = "priority", nullable = false)
    @Builder.Default
    private Integer priority = 0;

    @Column(name = "is_active", nullable = false)
    @Builder.Default
    private Boolean isActive = true;

    @Column(name = "rule_type", nullable = false)
    @Enumerated(EnumType.STRING)
    @Builder.Default
    private RuleType ruleType = RuleType.RESPONSE;

    @Column(name = "trigger_type", nullable = false)
    @Enumerated(EnumType.STRING)
    @Builder.Default
    private TriggerType triggerType = TriggerType.INTENT;

    @Column(name = "trigger_value")
    private String triggerValue; // Intent name, keyword, etc.

    @JsonFormat(pattern = DateUtils.STANDARD_JSON_FORMAT, timezone = DateUtils.STANDARD_TIMEZONE)
    @Column(name = "created_at", nullable = false, updatable = false)
    @Builder.Default
    private LocalDateTime createdAt = DateUtils.nowUtcLocalDateTime();

    @JsonFormat(pattern = DateUtils.STANDARD_JSON_FORMAT, timezone = DateUtils.STANDARD_TIMEZONE)
    @Column(name = "updated_at", nullable = false)
    @Builder.Default
    private LocalDateTime updatedAt = DateUtils.nowUtcLocalDateTime();

    @Column(name = "created_by", nullable = false)
    private String createdBy;

    @Column(name = "updated_by")
    private String updatedBy;

    @Column(name = "execution_count")
    @Builder.Default
    private Long executionCount = 0L;

    @JsonFormat(pattern = DateUtils.STANDARD_JSON_FORMAT, timezone = DateUtils.STANDARD_TIMEZONE)
    @Column(name = "last_executed_at")
    private LocalDateTime lastExecutedAt;

    @Column(name = "metadata", columnDefinition = "TEXT")
    private String metadata; // JSON for additional data

    @JsonFormat(pattern = DateUtils.STANDARD_JSON_FORMAT, timezone = DateUtils.STANDARD_TIMEZONE)
    @Column(name = "deleted_at")
    private LocalDateTime deletedAt;

    @Column(name = "deleted_by")
    private String deletedBy;





    /**
     * Increment execution count
     */
    public void incrementExecutionCount() {
        executionCount++;
        lastExecutedAt = DateUtils.nowUtcLocalDateTime();
    }

    private static final int MAX_TRIGGER_REGEX_LENGTH = 200;

    /**
     * Check if rule matches trigger
     */
    public boolean matchesTrigger(String intent, String message, Map<String, Object> context) {
        switch (triggerType) {
            case INTENT:
                return intent != null && intent.equals(triggerValue);
            case KEYWORD:
                return message != null && triggerValue != null
                    && message.toLowerCase().contains(triggerValue.toLowerCase());
            case REGEX:
                if (message == null || triggerValue == null
                        || triggerValue.isEmpty() || triggerValue.length() > MAX_TRIGGER_REGEX_LENGTH) {
                    return false;
                }
                try {
                    return message.matches(triggerValue);
                } catch (java.util.regex.PatternSyntaxException e) {
                    log.warn("⚠️ Invalid regex trigger for ruleId={}: {}", id, e.getMessage());
                    return false;
                }
            case CONDITION:
                // Evaluate custom condition (would need expression evaluator)
                return evaluateCondition(context);
            default:
                return false;
        }
    }

    /**
     * Evaluate custom condition (simplified)
     */
    private boolean evaluateCondition(Map<String, Object> context) {
        // CONDITION trigger type is not fully implemented yet
        // Return false as safe default until proper expression evaluator is added
        log.warn("⚠️ CONDITION trigger type is not fully implemented for ruleId={}. Defaulting to false.", id);
        return false;
    }

    // Enums
    public enum RuleType {
        RESPONSE,     // Direct response
        REDIRECT,     // Redirect to another flow
        WEBHOOK,      // Call webhook
        SCRIPT        // Execute custom script
    }

    public enum TriggerType {
        INTENT,       // Trigger by intent
        KEYWORD,      // Trigger by keyword
        REGEX,        // Trigger by regex
        CONDITION,    // Custom condition
        ALWAYS        // Always trigger
    }
}
