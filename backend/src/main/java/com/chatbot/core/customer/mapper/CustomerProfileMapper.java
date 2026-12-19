package com.chatbot.core.customer.mapper;

import com.chatbot.core.customer.dto.CustomerProfileResponse;
import com.chatbot.core.customer.model.CustomerProfile;
import org.springframework.stereotype.Component;

@Component
public class CustomerProfileMapper {

    public CustomerProfileResponse toResponse(CustomerProfile profile) {
        if (profile == null) return null;
        return new CustomerProfileResponse(
                profile.getId(),
                profile.getExternalId(),
                profile.getName(),
                profile.getEmail(),
                profile.getPhone(),
                profile.getAvatarUrl(),
                profile.getStatus() != null ? profile.getStatus().name() : null,
                profile.getTier() != null ? profile.getTier().name() : null,
                profile.getFirstContactAt(),
                profile.getLastContactAt(),
                profile.getTotalConversations(),
                profile.getTotalMessages(),
                profile.getAvgResponseTimeSeconds(),
                profile.getSatisfactionScore(),
                profile.getCustomAttributes(),
                profile.getTags(),
                profile.getPreferredLanguage(),
                profile.getTimezone(),
                profile.getIsBlocked(),
                profile.getBlockedReason(),
                profile.getBlockedAt()
        );
    }
}
