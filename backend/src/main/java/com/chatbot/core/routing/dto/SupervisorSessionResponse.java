package com.chatbot.core.routing.dto;

import com.chatbot.core.routing.model.SupervisorSession;
import lombok.Builder;

import java.time.LocalDateTime;
import java.util.Map;

@Builder
public record SupervisorSessionResponse(
        Long id,
        Long tenantId,
        Long supervisorId,
        Long conversationId,
        SupervisorSession.SessionType sessionType,
        SupervisorSession.SessionStatus sessionStatus,
        Long monitoredAgentId,
        LocalDateTime joinedAt,
        LocalDateTime leftAt,
        Integer durationSeconds,
        Boolean isSilent,
        Boolean canIntervene,
        Integer interventionCount,
        String notes,
        Integer rating,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {}
