package com.chatbot.core.tenant.dto;

import lombok.Builder;
import com.chatbot.core.tenant.model.DataDeletionRequest;
import java.time.Instant;

@Builder
public record DataDeletionRequestResponse(
        Long id,
        Long tenantId,
        String tenantKey,
        String requestedBy,
        String reason,
        DataDeletionRequest.Status status,
        Instant scheduledAt,
        Instant processedAt,
        String processedBy,
        String resultSummary,
        Instant createdAt,
        Instant updatedAt
) {}
