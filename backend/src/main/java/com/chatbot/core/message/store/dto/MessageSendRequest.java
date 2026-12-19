package com.chatbot.core.message.store.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record MessageSendRequest(
        @NotNull
        @Positive
        Long conversationId,
        @NotBlank
        String sender,
        @NotBlank
        String content,
        String messageType,
        String rawPayload
) {
    public MessageSendRequest(Long conversationId, String sender, String content, String messageType, String rawPayload) {
        this.conversationId = conversationId;
        this.sender = sender;
        this.content = content;
        this.messageType = messageType != null ? messageType : "text";
        this.rawPayload = rawPayload;
    }
}
