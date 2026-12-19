package com.chatbot.core.penny.dto;

import lombok.Builder;
import com.chatbot.shared.utils.DateUtils;
import com.fasterxml.jackson.annotation.JsonFormat;
import java.time.Instant;
import java.util.UUID;

@Builder
public record KnowledgeDocumentResponse(
        UUID id,
        UUID botId,
        Long tenantId,
        String documentName,
        String fileName,
        String fileType,
        Long fileSize,
        String fileUrl,
        String status,
        Integer totalPages,
        Integer totalChunks,
        String metadata,
        String uploadedBy,
        Instant createdAt,
        Instant updatedAt,
        Instant processedAt
) {}
