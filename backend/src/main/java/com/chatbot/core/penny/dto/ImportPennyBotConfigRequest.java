package com.chatbot.core.penny.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.List;
import java.util.Map;

@JsonIgnoreProperties(ignoreUnknown = true)
public record ImportPennyBotConfigRequest(
        Map<String, Object> botConfig,
        List<Map<String, Object>> rules,
        List<Map<String, Object>> templates
) {}
