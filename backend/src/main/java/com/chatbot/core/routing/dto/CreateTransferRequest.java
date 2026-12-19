package com.chatbot.core.routing.dto;

import com.chatbot.core.routing.model.ConversationTransfer;
import jakarta.validation.constraints.NotNull;
import lombok.Builder;

@Builder
public record CreateTransferRequest(
        @NotNull(message = "Conversation ID is required")
        Long conversationId,
        @NotNull(message = "From agent ID is required")
        Long fromAgentId,
        @NotNull(message = "To agent ID is required")
        Long toAgentId,
        String transferReason,
        ConversationTransfer.TransferType transferType,
        String notes,
        Long transferredBy
) {
    public CreateTransferRequest {
        if (transferType == null) {
            transferType = ConversationTransfer.TransferType.MANUAL;
        }
    }
}
