package com.chatbot.core.penny.rules.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.Map;

@JsonIgnoreProperties(ignoreUnknown = true)
public record DiffCustomLogicRequest(
        Map<String, Object> version1,
        Map<String, Object> version2
) {}
