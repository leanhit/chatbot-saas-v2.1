package com.chatbot.core.routing.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record TransferConversationRequest(
        Long conversationId,
        Long fromAgentId,
        Long toAgentId,
        String reason
) {}
