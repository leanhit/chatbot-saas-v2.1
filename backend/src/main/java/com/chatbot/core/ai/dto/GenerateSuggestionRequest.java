package com.chatbot.core.ai.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record GenerateSuggestionRequest(
    @NotNull Long conversationId,
    Long agentId,
    @Size(max = 20) String tone,
    @Size(max = 20) String language
) {
}
