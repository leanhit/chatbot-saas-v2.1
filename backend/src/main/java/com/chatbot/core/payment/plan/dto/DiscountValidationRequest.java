package com.chatbot.core.payment.plan.dto;

import java.math.BigDecimal;

public record DiscountValidationRequest(
        String code,
        Long userId,
        BigDecimal amount,
        String packageId
) {}
