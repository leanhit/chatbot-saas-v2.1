package com.chatbot.core.payment.transaction.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;

public record PaymentSimulationRequest(
        @NotBlank
        String referenceCode,
        @NotNull
        @Positive
        BigDecimal amount
) {}
