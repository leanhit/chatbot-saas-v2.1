package com.chatbot.core.payment.merchant.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.math.BigDecimal;

public record MerchantPaymentRequest(
        @NotBlank(message = "Merchant order ID is required")
        String merchantOrderId,
        @NotNull(message = "Amount is required") @Positive(message = "Amount must be positive")
        BigDecimal amount,
        String currency,
        String description,
        String returnUrl,
        String cancelUrl,
        String metadata
) {
    public MerchantPaymentRequest {
        if (currency == null) { currency = "VND"; }
    }
}
