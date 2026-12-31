package com.chatbot.core.message.store.dto;

import com.chatbot.core.message.store.model.ConversationStatus;

import java.util.UUID;

public record ConversationInboxFilterRequest(
        Boolean isTakenOverByAgent,
        String ownerId,
        UUID connectionId,
        ConversationStatus status,
        Long agentAssignedId,
        Boolean unassigned,
        Boolean unread,
        Boolean slaBreached,
        String connectionStatus
) {}
