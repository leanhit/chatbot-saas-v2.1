package com.chatbot.core.app.subscription.mapper;

import com.chatbot.core.app.registry.dto.AppResponse;
import com.chatbot.core.app.subscription.dto.SubscriptionResponse;
import com.chatbot.core.app.subscription.model.AppSubscription;
import org.springframework.stereotype.Component;

@Component
public class AppSubscriptionMapper {

    public SubscriptionResponse toResponse(AppSubscription subscription, AppResponse app) {
        if (subscription == null) {
            return null;
        }
        return SubscriptionResponse.builder()
                .id((Long) subscription.getId())
                .tenantId(subscription.getTenantId())
                .userId(subscription.getUserId())
                .subscriptionPlan(subscription.getSubscriptionPlan())
                .subscriptionStatus(subscription.getSubscriptionStatus())
                .subscriptionStart(subscription.getSubscriptionStart())
                .subscriptionEnd(subscription.getSubscriptionEnd())
                .autoRenew(subscription.getAutoRenew())
                .trialEnd(subscription.getTrialEnd())
                .createdAt(subscription.getCreatedAt())
                .updatedAt(subscription.getUpdatedAt())
                .createdBy(toLong(subscription.getCreatedBy()))
                .updatedBy(toLong(subscription.getUpdatedBy()))
                .app(app)
                .build();
    }

    private Long toLong(String value) {
        return value == null ? null : Long.valueOf(value);
    }
}
