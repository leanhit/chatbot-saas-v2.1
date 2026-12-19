package com.chatbot.core.analytics.dto;

import lombok.Builder;
import com.chatbot.core.analytics.model.FunnelStage;
import java.time.LocalDateTime;

@Builder
public record FunnelStageResponse(
        Long id,
        String name,
        Integer stageOrder,
        FunnelStage.MatchType matchType,
        String matchValue,
        Boolean active,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}
