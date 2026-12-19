package com.chatbot.core.penny.dto;

import lombok.Builder;
import com.chatbot.core.penny.model.PennyBotType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

@Builder
public record PennyBotRequest(
        String botName,
        PennyBotType botType,
        String tenantKey,
        String ownerId,
        String pennyBotId,
        String description
) {}
