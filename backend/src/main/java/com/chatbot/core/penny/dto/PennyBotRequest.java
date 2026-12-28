package com.chatbot.core.penny.dto;

import lombok.Builder;
import com.chatbot.core.penny.model.PennyBotType;

@Builder
public record PennyBotRequest(
        String botName,
        PennyBotType botType,
        String tenantKey,
        String ownerId,
        String pennyBotId,
        String description
) {}
