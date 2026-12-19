package com.chatbot.core.penny.kb.dto;

import jakarta.validation.constraints.NotBlank;

public record KnowledgeArticleRequest(
        @NotBlank(message = "title is required")
        String title,
        @NotBlank(message = "content is required")
        String content,
        String category,
        String tags,
        String sourceUrl,
        Boolean isActive,
        Integer priority
) {}
