package com.chatbot.core.analytics.dto;

import lombok.Builder;
import com.chatbot.core.analytics.model.FunnelStage;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

@Builder
public record FunnelStageRequest(
        @NotBlank(message = "name is required")
        String name,
        @NotNull(message = "stageOrder is required")
        @PositiveOrZero(message = "stageOrder must be >= 0")
        Integer stageOrder,
        @NotNull(message = "matchType is required")
        FunnelStage.MatchType matchType,
        String matchValue,
        Boolean active
) {}
