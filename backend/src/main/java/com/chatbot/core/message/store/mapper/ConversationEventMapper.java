package com.chatbot.core.message.store.mapper;

import com.chatbot.core.message.store.dto.ConversationEventResponse;
import com.chatbot.core.message.store.model.ConversationEvent;
import org.springframework.stereotype.Component;

/**
 * Mapping ConversationEvent → ConversationEventResponse.
 */
@Component
public class ConversationEventMapper {

    public ConversationEventResponse toResponse(ConversationEvent e) {
        if (e == null) return null;
        return ConversationEventResponse.builder()
                .id(e.getId()).conversationId(e.getConversationId()).eventType(e.getEventType()).actorType(e.getActorType()).actorId(e.getActorId()).fromValue(e.getFromValue()).toValue(e.getToValue()).metadata(e.getMetadata()).occurredAt(e.getOccurredAt())
                .build();
    }
}
