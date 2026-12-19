package com.chatbot.core.payment.plan.mapper;

import com.chatbot.core.payment.plan.dto.DiscountRequest;
import com.chatbot.core.payment.plan.dto.DiscountResponse;
import com.chatbot.core.payment.plan.model.Discount;
import org.springframework.stereotype.Component;

/**
 * Mapping giữa DiscountRequest/DiscountResponse và Discount entity.
 * Controller không map field trực tiếp; service làm việc trên entity.
 */
@Component
public class DiscountMapper {

    /** Request → entity mới (create). */
    public Discount toEntity(DiscountRequest request) {
        return Discount.builder()
                .code(request.code())
                .name(request.name())
                .discountType(request.discountType())
                .discountValue(request.discountValue())
                .minimumAmount(request.minimumAmount())
                .maximumDiscount(request.maximumDiscount())
                .usageLimit(request.usageLimit())
                .usageLimitPerUser(request.usageLimitPerUser())
                .isActive(request.isActive())
                .validFrom(request.validFrom())
                .validUntil(request.validUntil())
                .description(request.description())
                .applicablePackageId(request.applicablePackageId())
                .build();
    }

    /** Request → entity patch (update; code lấy từ path, không map). */
    public Discount toUpdateEntity(DiscountRequest request) {
        return Discount.builder()
                .name(request.name())
                .discountType(request.discountType())
                .discountValue(request.discountValue())
                .minimumAmount(request.minimumAmount())
                .maximumDiscount(request.maximumDiscount())
                .usageLimit(request.usageLimit())
                .usageLimitPerUser(request.usageLimitPerUser())
                .isActive(request.isActive())
                .validFrom(request.validFrom())
                .validUntil(request.validUntil())
                .description(request.description())
                .applicablePackageId(request.applicablePackageId())
                .build();
    }

    /** Entity → response (whitelist field public). */
    public DiscountResponse toResponse(Discount discount) {
        if (discount == null) return null;
        return DiscountResponse.builder()
                .id(discount.getId())
                .code(discount.getCode())
                .name(discount.getName())
                .discountType(discount.getDiscountType())
                .discountValue(discount.getDiscountValue())
                .minimumAmount(discount.getMinimumAmount())
                .maximumDiscount(discount.getMaximumDiscount())
                .usageLimit(discount.getUsageLimit())
                .usageCount(discount.getUsageCount())
                .usageLimitPerUser(discount.getUsageLimitPerUser())
                .isActive(discount.getIsActive())
                .validFrom(discount.getValidFrom())
                .validUntil(discount.getValidUntil())
                .description(discount.getDescription())
                .applicablePackageId(discount.getApplicablePackageId())
                .build();
    }
}
