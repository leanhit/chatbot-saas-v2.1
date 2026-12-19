package com.chatbot.core.customer.dto;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * Customer profile response DTO (record).
 */
public record CustomerProfileResponse(
        Long id,
        String externalId,
        String name,
        String email,
        String phone,
        String avatarUrl,
        String status,
        String tier,
        LocalDateTime firstContactAt,
        LocalDateTime lastContactAt,
        Integer totalConversations,
        Integer totalMessages,
        Integer avgResponseTimeSeconds,
        Double satisfactionScore,
        Map<String, Object> customAttributes,
        Map<String, Object> tags,
        String preferredLanguage,
        String timezone,
        Boolean isBlocked,
        String blockedReason,
        LocalDateTime blockedAt,
        List<CustomerTagResponse> customerTags,
        String stage,
        Long version
) {}
