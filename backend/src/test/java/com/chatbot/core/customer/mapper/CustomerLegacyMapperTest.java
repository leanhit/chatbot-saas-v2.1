package com.chatbot.core.customer.mapper;

import com.chatbot.core.customer.dto.CustomerResponse;
import com.chatbot.core.customer.dto.CustomerStatsResponse;
import com.chatbot.core.customer.port.ChannelCustomerProfile;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class CustomerLegacyMapperTest {

    private final CustomerLegacyMapper mapper = new CustomerLegacyMapper();

    @Test
    void mapsFacebookUserStatusFallbackNameAndUpdateTime() {
        LocalDateTime lastInteraction = LocalDateTime.of(2026, 12, 1, 9, 0);
        ChannelCustomerProfile user = new ChannelCustomerProfile(
                "psid-123456",
                null,
                "https://example.test/avatar.png",
                false,
                lastInteraction);

        CustomerResponse response = mapper.toResponse(user);

        assertEquals("psid-123456", response.psid());
        assertEquals("Customer psid-1", response.displayName());
        assertEquals("https://example.test/avatar.png", response.displayAvatar());
        assertEquals("PENDING", response.status());
        assertEquals(lastInteraction, response.updatedAt());
        assertEquals(0, response.totalPhones());
        assertNull(response.primaryPhone());
        assertNull(response.email());

        ChannelCustomerProfile completed = new ChannelCustomerProfile(
                "psid-123456",
                "Alice",
                "https://example.test/avatar.png",
                true,
                lastInteraction.plusHours(1));
        CustomerResponse mapped = mapper.toResponse(completed);
        assertEquals("Alice", mapped.displayName());
        assertEquals("COMPLETED", mapped.status());
        assertEquals(lastInteraction.plusHours(1), mapped.updatedAt());
        assertNull(mapper.toResponse(null));
    }

    @Test
    void mapsCustomerStatsContract() {
        CustomerStatsResponse response = mapper.toStatsResponse(100, 60, 40, 25);
        assertEquals(100, response.totalCustomers());
        assertEquals(60, response.pendingCustomers());
        assertEquals(40, response.completedCustomers());
        assertEquals(25, response.totalCapturedPhones());
    }
}
