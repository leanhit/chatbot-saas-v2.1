package com.chatbot.core.payment.plan.mapper;

import com.chatbot.core.payment.plan.dto.PackageRequest;
import com.chatbot.core.payment.plan.dto.PackageResponse;
import com.chatbot.core.payment.plan.model.Package;
import org.springframework.stereotype.Component;

/**
 * Mapping giữa PackageRequest/PackageResponse và Package entity.
 */
@Component
public class PackageMapper {

    /** Request → entity mới (create). */
    public Package toEntity(PackageRequest r) {
        Package p = new Package();
        apply(p, r);
        return p;
    }

    private void apply(Package p, PackageRequest r) {
        p.setPackageId(r.packageId());
        p.setName(r.name());
        p.setPrice(r.price());
        p.setCurrency(r.currency());
        p.setDuration(r.duration());
        p.setDescription(r.description());
        p.setMessageLimit(r.messageLimit());
        p.setChatbotLimit(r.chatbotLimit());
        p.setAiTokenLimit(r.aiTokenLimit() != null ? r.aiTokenLimit() : -1);
        p.setHasPrioritySupport(r.hasPrioritySupport());
        p.setHasAnalytics(r.hasAnalytics());
        p.setHasAdvancedAnalytics(r.hasAdvancedAnalytics());
        p.setHasCustomIntegrations(r.hasCustomIntegrations());
        p.setHasDedicatedSupport(r.hasDedicatedSupport());
        p.setHasCustomFeatures(r.hasCustomFeatures());
        p.setHasSlaGuarantee(r.hasSlaGuarantee());
        p.setIsActive(r.isActive());
        p.setSortOrder(r.sortOrder());
        p.setBadge(r.badge());
    }

    /** Entity → response (whitelist field public). */
    public PackageResponse toResponse(Package packageEntity) {
        if (packageEntity == null) return null;
        return PackageResponse.builder()
                .id(packageEntity.getId())
                .packageId(packageEntity.getPackageId())
                .name(packageEntity.getName())
                .price(packageEntity.getPrice())
                .currency(packageEntity.getCurrency())
                .duration(packageEntity.getDuration())
                .description(packageEntity.getDescription())
                .messageLimit(packageEntity.getMessageLimit())
                .chatbotLimit(packageEntity.getChatbotLimit())
                .aiTokenLimit(packageEntity.getAiTokenLimit())
                .channelLimit(packageEntity.getChannelLimit())
                .hasPrioritySupport(packageEntity.getHasPrioritySupport())
                .hasAnalytics(packageEntity.getHasAnalytics())
                .hasAdvancedAnalytics(packageEntity.getHasAdvancedAnalytics())
                .hasCustomIntegrations(packageEntity.getHasCustomIntegrations())
                .hasDedicatedSupport(packageEntity.getHasDedicatedSupport())
                .hasCustomFeatures(packageEntity.getHasCustomFeatures())
                .hasSlaGuarantee(packageEntity.getHasSlaGuarantee())
                .isActive(packageEntity.getIsActive())
                .sortOrder(packageEntity.getSortOrder())
                .badge(packageEntity.getBadge())
                .formattedPrice(packageEntity.getFormattedPrice())
                .build();
    }
}
