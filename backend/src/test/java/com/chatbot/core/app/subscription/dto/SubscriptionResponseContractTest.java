package com.chatbot.core.app.subscription.dto;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class SubscriptionResponseContractTest {

    @Test
    void serializesLegacyBeanFieldNames() {
        SubscriptionResponse response = SubscriptionResponse.builder()
                .id(12L)
                .tenantId(34L)
                .userId(56L)
                .createdBy(78L)
                .updatedBy(90L)
                .build();

        JsonNode json = new ObjectMapper().valueToTree(response);

        assertEquals(12L, json.path("id").asLong());
        assertEquals(34L, json.path("tenantId").asLong());
        assertEquals(56L, json.path("userId").asLong());
        assertEquals(78L, json.path("createdBy").asLong());
        assertEquals(90L, json.path("updatedBy").asLong());
        assertFalse(json.has("getUpdatedBy"));
    }
}
