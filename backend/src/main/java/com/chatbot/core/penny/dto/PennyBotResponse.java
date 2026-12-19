package com.chatbot.core.penny.dto;

import lombok.Builder;
import com.chatbot.core.penny.model.PennyBotType;
import com.chatbot.shared.utils.DateUtils;
import com.fasterxml.jackson.annotation.JsonFormat;
import java.time.LocalDateTime;
import java.util.UUID;

@Builder
public record PennyBotResponse(
        UUID id,
        String botName,
        PennyBotType botType,
        String tenantKey,
        String ownerId,
        String pennyBotId,
        String description,
        Boolean isActive,
        Boolean isEnabled,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {}
