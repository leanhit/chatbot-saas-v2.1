package com.chatbot.core.training.dto;

import lombok.Builder;
import com.chatbot.core.training.model.AgentOnboardingProgress;

@Builder
public record AgentOnboardingProgressResponse(
        Long id,
        Long agentId,
        Long taskId,
        String status,
        String startedAt,
        String completedAt,
        Integer timeSpentSeconds,
        String notes,
        String supervisorApproval,
        Long supervisorId,
        String supervisorComments,
        String approvedAt
) {}
