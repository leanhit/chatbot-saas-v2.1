package com.chatbot.core.penny.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record PennyBotChatRequest(String message, String testMode) {}
