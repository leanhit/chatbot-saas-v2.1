package com.chatbot.core.message.store.takeover.mapper;

import com.chatbot.core.message.store.takeover.dto.ActiveTakeoverResponse;
import com.chatbot.core.message.store.takeover.dto.TakeoverStatusResponse;
import com.chatbot.core.message.store.model.Conversation;
import org.springframework.stereotype.Component;

@Component
public class TakeoverResponseMapper {

    public TakeoverStatusResponse toStatusResponse(Long conversationId, Conversation conversation) {
        return new TakeoverStatusResponse(
                conversationId,
                conversation.getIsTakenOverByAgent() != null && conversation.getIsTakenOverByAgent(),
                conversation.getAgentAssignedId() != null ? conversation.getAgentAssignedId().toString() : "",
                conversation.getStatus() != null ? conversation.getStatus().name() : "open"
        );
    }

    public ActiveTakeoverResponse toActiveTakeoverResponse(Conversation conversation) {
        return new ActiveTakeoverResponse(
                conversation.getId(),
                conversation.getExternalUserId(),
                conversation.getUserName() != null ? conversation.getUserName() : "",
                conversation.getAgentAssignedId() != null ? conversation.getAgentAssignedId() : "",
                conversation.getStatus() != null ? conversation.getStatus().name() : null,
                conversation.getUpdatedAt() != null ? conversation.getUpdatedAt().toString() : ""
        );
    }
}
