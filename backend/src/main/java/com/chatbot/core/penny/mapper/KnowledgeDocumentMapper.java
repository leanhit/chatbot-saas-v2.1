package com.chatbot.core.penny.mapper;

import com.chatbot.core.penny.dto.KnowledgeDocumentResponse;
import com.chatbot.core.penny.model.PennyKnowledgeDocument;
import com.chatbot.shared.utils.DateUtils;
import org.springframework.stereotype.Component;

/**
 * Mapping PennyKnowledgeDocument → KnowledgeDocumentResponse.
 */
@Component
public class KnowledgeDocumentMapper {

    public KnowledgeDocumentResponse toResponse(PennyKnowledgeDocument d) {
        if (d == null) return null;
        return KnowledgeDocumentResponse.builder()
                .id(d.getId())
                .botId(d.getBotId())
                .tenantId(d.getTenantId())
                .documentName(d.getDocumentName())
                .fileName(d.getFileName())
                .fileType(d.getFileType())
                .fileSize(d.getFileSize())
                .fileUrl(d.getFileUrl())
                .status(d.getStatus())
                .totalPages(d.getTotalPages())
                .totalChunks(d.getTotalChunks())
                .metadata(d.getMetadata())
                .uploadedBy(d.getUploadedBy())
                .createdAt(DateUtils.toInstant(d.getCreatedAt()))
                .updatedAt(DateUtils.toInstant(d.getUpdatedAt()))
                .processedAt(DateUtils.toInstant(d.getProcessedAt()))
                .build();
    }
}
