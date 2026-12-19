package com.chatbot.core.payment.plan.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.LocalDateTime;

public record DiscountRequest(
        @NotBlank(message = "Discount code is required")
        String code,
        @NotBlank(message = "Discount name is required")
        String name,
        @NotNull(message = "Discount type is required")
        com.chatbot.core.payment.plan.model.Discount.DiscountType discountType,
        @NotNull(message = "Discount value is required")
        BigDecimal discountValue,
        @NotNull(message = "Minimum amount is required")
        BigDecimal minimumAmount,
        BigDecimal maximumDiscount,
        Integer usageLimit,
        Integer usageLimitPerUser,
        Boolean isActive,
        @NotNull(message = "Valid from date is required")
        LocalDateTime validFrom,
        @NotNull(message = "Valid until date is required")
        LocalDateTime validUntil,
        String description,
        String applicablePackageId
) {
    public DiscountRequest {
        if (isActive == null) {
            isActive = true;
        }
    }
}
