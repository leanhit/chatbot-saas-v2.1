package com.chatbot.core.message.store.mapper;

import com.chatbot.core.message.store.dto.AgentResponse;
import com.chatbot.core.message.store.model.Agent;
import org.springframework.stereotype.Component;

@Component
public class AgentMapper {

    public AgentResponse toResponse(Agent agent) {
        return new AgentResponse(
                agent.getId(),
                agent.getUserId(),
                agent.getName(),
                agent.getEmail(),
                agent.getRole() != null ? agent.getRole().name() : null,
                agent.getStatus() != null ? agent.getStatus().name() : null,
                agent.getCurrentLoad(),
                agent.getMaxConcurrentConversations(),
                agent.getSkills(),
                agent.getAssignmentPreferences(),
                agent.getActive(),
                agent.getBio(),
                agent.getPhoneNumber(),
                agent.getAvatarUrl(),
                agent.getCreatedAt(),
                agent.getUpdatedAt(),
                agent.getLastActivityAt(),
                agent.getTenantId()
        );
    }
}
