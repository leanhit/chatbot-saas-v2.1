package com.chatbot.core.penny.rules.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.List;
import java.util.Map;

@JsonIgnoreProperties(ignoreUnknown = true)
public record UpdateResponseTemplateRequest(
        String name,
        String description,
        String intent,
        String templateText,
        String templateType,
        String language,
        Integer priority,
        Boolean isActive,
        Map<String, Object> variables,
        List<Map<String, Object>> quickReplies,
        String shortcut,
        String category,
        String scope
) {}
