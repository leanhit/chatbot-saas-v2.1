package com.chatbot.core.penny.kb.mapper;

import com.chatbot.core.penny.kb.dto.KnowledgeArticleResponse;
import com.chatbot.core.penny.kb.KnowledgeArticle;
import org.springframework.stereotype.Component;

/**
 * Mapping KnowledgeArticle → KnowledgeArticleResponse.
 */
@Component
public class KnowledgeArticleMapper {

    public KnowledgeArticleResponse toResponse(KnowledgeArticle a) {
        if (a == null) return null;
        return KnowledgeArticleResponse.builder()
                .id(a.getId())
                .botId(a.getBotId())
                .tenantId(a.getTenantId())
                .title(a.getTitle())
                .content(a.getContent())
                .category(a.getCategory())
                .tags(a.getTags())
                .embeddingModel(a.getEmbeddingModel())
                .sourceUrl(a.getSourceUrl())
                .isActive(a. isActive())
                .priority(a.getPriority())
                .createdAt(a.getCreatedAt())
                .updatedAt(a.getUpdatedAt())
                .createdBy(a.getCreatedBy())
                .build();
    }
}
