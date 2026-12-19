package com.chatbot.core.payment.transaction.dto;

import java.math.BigDecimal;

public record PaymentSimulationRequest(
        String referenceCode,
        BigDecimal amount
) {}
