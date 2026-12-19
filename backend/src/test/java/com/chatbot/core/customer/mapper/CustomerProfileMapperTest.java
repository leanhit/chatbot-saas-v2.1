package com.chatbot.core.customer.mapper;

import com.chatbot.core.customer.dto.CustomerProfileResponse;
import com.chatbot.core.customer.model.CustomerProfile;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class CustomerProfileMapperTest {

    private final CustomerProfileMapper mapper = new CustomerProfileMapper(new CustomerTagMapper());

    @Test
    void mapsCustomerProfileFieldsAndEnumNames() {
        LocalDateTime firstContactAt = LocalDateTime.of(2026, 12, 1, 8, 0);
        LocalDateTime blockedAt = firstContactAt.plusDays(2);
        CustomerProfile profile = CustomerProfile.builder()
                .id(1L)
                .externalId("external-1")
                .name("Customer")
                .email("customer@example.test")
                .phone("+10000000000")
                .avatarUrl("avatar.png")
                .status(CustomerProfile.CustomerStatus.BLOCKED)
                .tier(CustomerProfile.CustomerTier.PREMIUM)
                .firstContactAt(firstContactAt)
                .lastContactAt(blockedAt)
                .totalConversations(3)
                .totalMessages(12)
                .avgResponseTimeSeconds(45)
                .satisfactionScore(4.5)
                .customAttributes(Map.of("source", "web"))
                .tags(Map.of("vip", true))
                .preferredLanguage("vi")
                .timezone("Asia/Ho_Chi_Minh")
                .isBlocked(true)
                .blockedReason("request")
                .blockedAt(blockedAt)
                .build();

        CustomerProfileResponse response = mapper.toResponse(profile);

        assertEquals(1L, response.id());
        assertEquals("external-1", response.externalId());
        assertEquals("Customer", response.name());
        assertEquals("customer@example.test", response.email());
        assertEquals("+10000000000", response.phone());
        assertEquals("avatar.png", response.avatarUrl());
        assertEquals("BLOCKED", response.status());
        assertEquals("PREMIUM", response.tier());
        assertEquals(firstContactAt, response.firstContactAt());
        assertEquals(blockedAt, response.lastContactAt());
        assertEquals(3, response.totalConversations());
        assertEquals(12, response.totalMessages());
        assertEquals(45, response.avgResponseTimeSeconds());
        assertEquals(4.5, response.satisfactionScore());
        assertEquals(profile.getCustomAttributes(), response.customAttributes());
        assertEquals(profile.getTags(), response.tags());
        assertEquals("vi", response.preferredLanguage());
        assertEquals("Asia/Ho_Chi_Minh", response.timezone());
        assertEquals(true, response.isBlocked());
        assertEquals("request", response.blockedReason());
        assertEquals(blockedAt, response.blockedAt());
    }

    @Test
    void mapsNullEnumsAsNull() {
        CustomerProfile profile = new CustomerProfile();

        CustomerProfileResponse response = mapper.toResponse(profile);

        assertNull(response.status());
        assertNull(response.tier());
        assertNull(mapper.toResponse(null));
    }
}
