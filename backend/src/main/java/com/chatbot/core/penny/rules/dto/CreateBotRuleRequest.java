package com.chatbot.core.penny.rules.dto;

import com.chatbot.core.penny.rules.BotRule;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Builder;

/**
 * DTO for creating a new bot rule
 */
public record CreateBotRuleRequest(
        @NotBlank(message = "Rule name is required")
        String ruleName,
        String description,
        String condition,
        @NotBlank(message = "Action is required")
        String action,
        @NotNull(message = "Rule type is required")
        BotRule.RuleType ruleType,
        @NotNull(message = "Trigger type is required")
        BotRule.TriggerType triggerType,
        String triggerValue,
        @Min(value = 0, message = "Priority must be at least 0") @Max(value = 100, message = "Priority must be at most 100")
        Integer priority
) {}
