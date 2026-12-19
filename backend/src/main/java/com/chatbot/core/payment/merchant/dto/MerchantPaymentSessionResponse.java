package com.chatbot.core.payment.merchant.dto;

import lombok.Builder;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Builder
public record MerchantPaymentSessionResponse(
        Long id,
        String sessionId,
        Long merchantId,
        Long tenantId,
        String merchantOrderId,
        BigDecimal amount,
        String currency,
        String description,
        String returnUrl,
        String cancelUrl,
        String metadata,
        String status,
        String paymentReferenceCode,
        String bankTransactionId,
        LocalDateTime expiresAt,
        LocalDateTime completedAt,
        LocalDateTime cancelledAt,
        LocalDateTime failedAt,
        String failureReason,
        LocalDateTime webhookSentAt,
        String webhookStatus,
        Integer webhookRetryCount,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {}
