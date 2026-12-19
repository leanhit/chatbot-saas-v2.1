package com.chatbot.core.routing.dto;

import lombok.Builder;

import java.time.LocalDateTime;
import java.util.Map;

@Builder
public record AgentWorkloadDto(
        Long id,
        Long tenantId,
        Long agentId,
        String agentName,
        String agentEmail,
        Long teamId,
        String teamName,
        Integer activeConversations,
        Integer maxConcurrentConversations,
        String status,
        Integer priorityScore,
        LocalDateTime lastActivityAt,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        Double workloadPercentage,
        Boolean isAvailable,
        Integer availableSlots
) {}
