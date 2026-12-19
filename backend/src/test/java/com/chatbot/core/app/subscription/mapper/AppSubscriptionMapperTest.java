package com.chatbot.core.app.subscription.mapper;

import com.chatbot.core.app.registry.dto.AppResponse;
import com.chatbot.core.app.subscription.dto.SubscriptionResponse;
import com.chatbot.core.app.subscription.model.AppSubscription;
import com.chatbot.core.app.subscription.model.SubscriptionPlan;
import com.chatbot.core.app.subscription.model.SubscriptionStatus;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

class AppSubscriptionMapperTest {

    private final AppSubscriptionMapper mapper = new AppSubscriptionMapper();

    @Test
    void mapsSubscriptionFieldsAndLinkedAppWithoutChangingOptionalConfigData() {
        LocalDateTime started = LocalDateTime.of(2026, 12, 1, 9, 0);
        AppSubscription subscription = new AppSubscription();
        subscription.setId(12L);
        subscription.setTenantId(34L);
        subscription.setUserId(56L);
        subscription.setSubscriptionPlan(SubscriptionPlan.FREE);
        subscription.setSubscriptionStatus(SubscriptionStatus.TRIAL);
        subscription.setSubscriptionStart(started);
        subscription.setAutoRenew(false);
        subscription.setCreatedBy("78");
        subscription.setUpdatedBy("90");
        AppResponse app = AppResponse.builder().id(21L).name("example").build();

        SubscriptionResponse response = mapper.toResponse(subscription, app);

        assertEquals(12L, response.id());
        assertEquals(34L, response.tenantId());
        assertEquals(56L, response.userId());
        assertEquals(SubscriptionPlan.FREE, response.subscriptionPlan());
        assertEquals(SubscriptionStatus.TRIAL, response.subscriptionStatus());
        assertEquals(started, response.subscriptionStart());
        assertEquals(false, response.autoRenew());
        assertEquals(78L, response.createdBy());
        assertEquals(90L, response.updatedBy());
        assertSame(app, response.app());
        assertNull(response.configData());
        assertNull(mapper.toResponse(null, app));
    }
}
