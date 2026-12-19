package com.chatbot.core.training.dto;

import lombok.Builder;

@Builder
public record AwardCertificationRequest(
        Long agentId,
        Long certificationLevelId,
        String issuedBy
) {}
