package com.chatbot.core.penny.rules.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record ToggleCustomLogicRequest(Boolean enabled) {}
