package com.chatbot.core.customer.mapper;

import com.chatbot.core.customer.dto.FollowUpResponse;
import com.chatbot.core.customer.model.FollowUp;
import org.springframework.stereotype.Component;

@Component
public class FollowUpMapper {

    public FollowUpResponse toResponse(FollowUp f, String customerName, String agentName) {
        return new FollowUpResponse(
                f.getId(),
                f.getCustomerProfileId(),
                customerName,
                f.getTitle(),
                f.getNote(),
                f.getDueAt(),
                f.getStatus() != null ? f.getStatus().name() : null,
                f.getAssignedAgentId(),
                agentName,
                f.getCompletedAt(),
                f.getCompletedBy(),
                f.getReminderSentAt(),
                f.getCreatedAt(),
                f.getUpdatedAt()
        );
    }
}
