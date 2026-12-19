package com.chatbot.core.app.subscription.dto;

import com.chatbot.core.app.subscription.model.SubscriptionPlan;
import com.chatbot.core.app.subscription.model.SubscriptionStatus;
import com.chatbot.core.app.registry.dto.AppResponse;
import java.time.LocalDateTime;
import lombok.Builder;
import java.util.Map;

@Builder
public record SubscriptionResponse(
        Long id,
        AppResponse app,
        Long tenantId,
        Long userId,
        SubscriptionPlan subscriptionPlan,
        SubscriptionStatus subscriptionStatus,
        LocalDateTime subscriptionStart,
        LocalDateTime subscriptionEnd,
        Boolean autoRenew,
        LocalDateTime trialEnd,
        Map<String, Object> configData,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        Long createdBy,
        Long updatedBy
) {
    public Long getUpdatedBy() {
        return updatedBy;
    }
}
