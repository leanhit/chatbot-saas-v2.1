package com.chatbot.core.tenant.dto;

public record TenantInterHubUserProfileResponse(
        String userId,
        String email,
        String role,
        boolean isActive,
        String createdAt,
        String updatedAt,
        String errorMessage
) {}
