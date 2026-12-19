package com.chatbot.core.routing.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record SendSupervisorWhisperRequest(String content) {}
