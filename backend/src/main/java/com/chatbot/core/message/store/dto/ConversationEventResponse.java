package com.chatbot.core.message.store.dto;

import lombok.Builder;

import java.time.LocalDateTime;

@Builder
public record ConversationEventResponse(
        Long id,
        Long conversationId,
        String eventType,
        String actorType,
        String actorId,
        String fromValue,
        String toValue,
        String metadata,
        LocalDateTime occurredAt
) {}
