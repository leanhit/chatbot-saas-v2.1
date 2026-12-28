package com.chatbot.core.training.dto;

import lombok.Builder;

@Builder
public record AgentCertificationResponse(
        Long id,
        Long agentId,
        Long certificationLevelId,
        String status,
        String issuedAt,
        String expiresAt,
        String certificateNumber,
        String issuedBy,
        String revokedAt,
        String revocationReason,
        String revokedBy,
        String notes
) {}
