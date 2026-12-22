package com.chatbot.core.payment.plan.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;

public record DiscountValidationRequest(
        @NotBlank String code,
        Long userId,
        @NotNull @Positive BigDecimal amount,
        String packageId
) {}
