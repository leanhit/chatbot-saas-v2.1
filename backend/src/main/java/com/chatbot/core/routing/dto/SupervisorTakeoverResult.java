package com.chatbot.core.routing.dto;

import lombok.Builder;

import java.time.LocalDateTime;

@Builder
public record SupervisorTakeoverResult(
        Long conversationId,
        Long supervisorId,
        boolean success,
        Long sessionId,
        String sessionType,
        LocalDateTime takenOverAt,
        LocalDateTime releasedAt,
        String reason
) {}
