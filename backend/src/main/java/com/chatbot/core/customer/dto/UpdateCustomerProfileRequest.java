package com.chatbot.core.customer.dto;

import lombok.Builder;
import jakarta.validation.constraints.Email;

import java.util.Map;

@Builder
public record UpdateCustomerProfileRequest(
        String name,
        @Email(message = "invalid email")
        String email,
        String phone,
        String avatarUrl,
        String status,
        String tier,
        String preferredLanguage,
        String timezone,
        Map<String, Object> customAttributes,
        Map<String, Object> tags,
        Boolean isBlocked,
        String blockedReason
) {}
