package com.chatbot.core.customer.dto;

import java.time.LocalDateTime;

/**
 * Customer response DTO (record).
 */
public record CustomerResponse(
        String psid,
        String displayName,
        String displayAvatar,
        String primaryPhone,
        String email,
        Integer totalPhones,
        String status,
        LocalDateTime updatedAt
) {}
