package com.chatbot.spokes.facebook.webhook.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Builder;

import java.util.List;

public record MessageSendResponseDto(
        @JsonProperty("message_id")
        String messageId,
        @JsonProperty("recipient_id")
        String recipientId,
        String status,
        @JsonProperty("thread_id")
        String threadId,
        @JsonProperty("attachment_id")
        String attachmentId,
        List<String> errors,
        @JsonProperty("sent_at")
        Long sentAt,
        @JsonProperty("messaging_type")
        String messagingType,
        @JsonProperty("notification_type")
        String notificationType,
        @JsonProperty("message_tag")
        String messageTag,
        @JsonProperty("persona_id")
        String personaId,
        @JsonProperty("custom_thread_id")
        String customThreadId,
        @JsonProperty("sender_action_id")
        String senderActionId,
        @JsonProperty("custom_payload")
        Object customPayload
) {public boolean isSuccess() {
        return messageId != null && (errors == null || errors.isEmpty());
    }
public boolean hasErrors() {
        return errors != null && !errors.isEmpty();
    }
public String getFirstError() {
        if (hasErrors()) {
            return errors.get(0);
        }
        return null;
    }
}
