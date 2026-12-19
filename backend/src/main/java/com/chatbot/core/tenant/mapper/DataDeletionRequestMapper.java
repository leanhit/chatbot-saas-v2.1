package com.chatbot.core.tenant.mapper;

import com.chatbot.core.tenant.dto.DataDeletionRequestResponse;
import com.chatbot.core.tenant.model.DataDeletionRequest;
import com.chatbot.shared.utils.DateUtils;
import org.springframework.stereotype.Component;

/**
 * Mapping DataDeletionRequest → DataDeletionRequestResponse.
 */
@Component
public class DataDeletionRequestMapper {

    public DataDeletionRequestResponse toResponse(DataDeletionRequest r) {
        if (r == null) return null;
        return DataDeletionRequestResponse.builder()
                .id(r.getId())
                .tenantId(r.getTenantId())
                .tenantKey(r.getTenantKey())
                .requestedBy(r.getRequestedBy())
                .reason(r.getReason())
                .status(r.getStatus())
                .scheduledAt(DateUtils.toInstant(r.getScheduledAt()))
                .processedAt(DateUtils.toInstant(r.getProcessedAt()))
                .processedBy(r.getProcessedBy())
                .resultSummary(r.getResultSummary())
                .createdAt(DateUtils.toInstant(r.getCreatedAt()))
                .updatedAt(DateUtils.toInstant(r.getUpdatedAt()))
                .build();
    }
}
