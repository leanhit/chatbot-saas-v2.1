package com.chatbot.core.payment.plan.dto;

import lombok.Builder;
import com.chatbot.core.payment.plan.model.Discount;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Builder
public record DiscountResponse(
        Long id,
        String code,
        String name,
        Discount.DiscountType discountType,
        BigDecimal discountValue,
        BigDecimal minimumAmount,
        BigDecimal maximumDiscount,
        Integer usageLimit,
        Integer usageCount,
        Integer usageLimitPerUser,
        Boolean isActive,
        LocalDateTime validFrom,
        LocalDateTime validUntil,
        String description,
        String applicablePackageId
) {}
