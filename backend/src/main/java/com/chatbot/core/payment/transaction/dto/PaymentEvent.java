package com.chatbot.core.payment.transaction.dto;

import lombok.Builder;

import java.time.LocalDateTime;

@Builder
public record PaymentEvent(
        String referenceCode,
        Long userId,
        Long tenantId,
        String amount,
        String currency,
        String description,
        String status,
        String bankTransactionId,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        LocalDateTime completedAt,
        LocalDateTime expiresAt,
        String type
) {}
