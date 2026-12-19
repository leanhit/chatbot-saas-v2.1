package com.chatbot.core.webchat.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record WebChatMessageRequest(
        @NotBlank(message = "visitorId is required")
        @Size(max = 100)
        String visitorId,

        @NotBlank(message = "content is required")
        @Size(max = 4000)
        String content,

        @Size(max = 200)
        String visitorName,

        /** Client-generated message ID for idempotency */
        @Size(max = 100)
        String clientMessageId
) {}
