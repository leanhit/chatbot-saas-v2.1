package com.chatbot.core.customer.mapper;

import com.chatbot.core.customer.dto.CustomerProfileResponse;
import com.chatbot.core.customer.dto.CustomerTagResponse;
import com.chatbot.core.customer.model.CustomerProfile;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Comparator;
import java.util.List;

@Component
@RequiredArgsConstructor
public class CustomerProfileMapper {

    private final CustomerTagMapper customerTagMapper;

    public CustomerProfileResponse toResponse(CustomerProfile profile) {
        if (profile == null) return null;
        List<CustomerTagResponse> customerTags = profile.getCustomerTags() == null
                ? List.of()
                : profile.getCustomerTags().stream()
                        .map(customerTagMapper::toResponse)
                        .sorted(Comparator.comparing(CustomerTagResponse::name,
                                Comparator.nullsLast(String::compareToIgnoreCase)))
                        .toList();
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
                profile.getBlockedAt(),
                customerTags,
                profile.getPipelineStage() != null ? profile.getPipelineStage().name() : null,
                profile.getVersion()
        );
    }
}
