package com.chatbot.core.training.dto;

import lombok.Builder;

@Builder
public record ManualSkillAssessmentRequest(
        Long agentId,
        String category,
        Integer score,
        String notes,
        Long supervisorId
) {}
