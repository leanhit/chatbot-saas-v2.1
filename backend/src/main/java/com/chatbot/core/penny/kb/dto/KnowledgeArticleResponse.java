package com.chatbot.core.penny.kb.dto;

import com.chatbot.core.penny.kb.KnowledgeArticle;
import lombok.Builder;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Knowledge article API response. The embedding vector is NEVER exposed.
 */
@Builder
public record KnowledgeArticleResponse(
        UUID id,
        UUID botId,
        Long tenantId,
        String title,
        String content,
        String category,
        String tags,
        String embeddingModel,
        String sourceUrl,
        boolean isActive,
        Integer priority,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        String createdBy
) {}
