package com.chatbot.core.routing.dto;

import com.chatbot.core.routing.model.ConversationTransfer;
import lombok.Builder;

import java.time.LocalDateTime;
import java.util.Map;

@Builder
public record ConversationTransferResponse(
        Long id,
        Long tenantId,
        Long conversationId,
        Long fromAgentId,
        Long toAgentId,
        String transferReason,
        ConversationTransfer.TransferType transferType,
        ConversationTransfer.TransferStatus status,
        String notes,
        Long transferredBy,
        LocalDateTime acceptedAt,
        LocalDateTime rejectedAt,
        LocalDateTime completedAt,
        LocalDateTime createdAt
) {}
