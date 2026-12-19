package com.chatbot.core.payment.transaction.dto;

import lombok.Builder;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.math.BigDecimal;

@Builder
public record DepositRequest(
        @NotNull(message = "Amount is required") @Positive(message = "Amount must be positive")
        BigDecimal amount,
        String currency,
        String description,
        String targetPackageId,
        String discountCode
) {
    public DepositRequest {
        if (currency == null) { currency = "VND"; } if (description == null) { description = "Nạp tiền vào tài khoản"; }
    }
}
