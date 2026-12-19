package com.chatbot.core.payment.merchant.dto;

import lombok.Builder;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Builder
public record MerchantPaymentResponse(
        String sessionId,
        String merchantOrderId,
        BigDecimal amount,
        String currency,
        String description,
        String status,
        String checkoutUrl,
        LocalDateTime expiresAt,
        LocalDateTime createdAt
) {}
