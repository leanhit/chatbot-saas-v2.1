package com.chatbot.core.penny.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record CreatePennyBotApiKeyRequest(String name) {}
