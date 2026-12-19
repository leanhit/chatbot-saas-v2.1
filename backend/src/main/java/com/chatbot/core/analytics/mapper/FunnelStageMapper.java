package com.chatbot.core.analytics.mapper;

import com.chatbot.core.analytics.dto.FunnelStageResponse;
import com.chatbot.core.analytics.model.FunnelStage;
import org.springframework.stereotype.Component;

/**
 * Mapping FunnelStage → FunnelStageResponse.
 */
@Component
public class FunnelStageMapper {

    public FunnelStageResponse toResponse(FunnelStage s) {
        if (s == null) return null;
        return new FunnelStageResponse(
                s.getId(), s.getName(), s.getStageOrder(), s.getMatchType(),
                s.getMatchValue(), s.getActive(), s.getCreatedAt(), s.getUpdatedAt());
    }
}
