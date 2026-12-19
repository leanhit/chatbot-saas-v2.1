package com.chatbot.core.penny.rules.dto;

import com.chatbot.core.penny.rules.BotRule;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Builder;

/**
 * DTO for updating an existing bot rule
 */
public record UpdateBotRuleRequest(
        String ruleName,
        String description,
        String condition,
        String action,
        @Min(value = 0, message = "Priority must be at least 0") @Max(value = 100, message = "Priority must be at most 100")
        Integer priority,
        Boolean isActive
) {}
