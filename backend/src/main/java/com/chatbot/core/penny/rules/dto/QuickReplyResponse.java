package com.chatbot.core.penny.rules.dto;

import java.util.UUID;

/**
 * DTO nhẹ cho quick reply picker trong composer.
 */
public record QuickReplyResponse(
        UUID templateId,
        String name,
        String description,
        String shortcut,
        String category,
        String language,
        String scope,
        String templateText,
        Integer priority,
        Long usageCount
) {}
