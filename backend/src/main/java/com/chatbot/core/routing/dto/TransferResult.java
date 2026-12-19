package com.chatbot.core.routing.dto;

import lombok.Builder;

@Builder
public record TransferResult(
        Long conversationId,
        boolean transferred,
        Long fromAgentId,
        Long toAgentId,
        Long transferId,
        String transferType,
        String status,
        String reason
) {}
