package com.chatbot.core.message.store.dto;

import jakarta.validation.constraints.NotBlank;

public record UpdateAgentStatusRequest(
        @NotBlank
        String status
) {}
