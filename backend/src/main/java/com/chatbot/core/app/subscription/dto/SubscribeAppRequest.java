package com.chatbot.core.app.subscription.dto;

import com.chatbot.core.app.subscription.model.SubscriptionPlan;
import jakarta.validation.constraints.NotNull;
import lombok.Builder;
import java.util.Map;

@Builder
public record SubscribeAppRequest(
        @NotNull(message = "App ID is required")
        Long appId,
        @NotNull(message = "Tenant ID is required")
        Long tenantId,
        @NotNull(message = "Subscription plan is required")
        SubscriptionPlan subscriptionPlan,
        Boolean autoRenew,
        Map<String, Object> configData
) {
    public SubscribeAppRequest {
        if (autoRenew == null) {
            autoRenew = false;
        }
    }

    public Map<String, Object> getConfigData() {
        return configData;
    }
}
