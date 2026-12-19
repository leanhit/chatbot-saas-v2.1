package com.chatbot.core.tenant.dto;

import lombok.Builder;
import com.chatbot.core.tenant.model.DataDeletionRequest;
import com.chatbot.shared.utils.DateUtils;
import com.fasterxml.jackson.annotation.JsonFormat;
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
