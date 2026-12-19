package com.chatbot.core.penny.controller;

import com.chatbot.core.penny.dto.UpdatePennyBotRequest;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UpdatePennyBotRequestContractTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void updateRequestPreservesPartialFieldPresenceAndFalseValues() throws Exception {
        UpdatePennyBotRequest missing = objectMapper.readValue("{}", UpdatePennyBotRequest.class);
        UpdatePennyBotRequest request = objectMapper.readValue(
                "{\"botName\":null,\"isActive\":false,\"isEnabled\":true,\"ignored\":\"value\"}",
                UpdatePennyBotRequest.class);

        assertTrue(missing.toUpdateMap().isEmpty());
        Map<String, Object> updates = request.toUpdateMap();
        assertTrue(updates.containsKey("botName"));
        assertNull(updates.get("botName"));
        assertFalse((Boolean) request.toUpdateMap().get("isActive"));
        assertTrue((Boolean) request.toUpdateMap().get("isEnabled"));
        assertEquals(3, request.toUpdateMap().size());
    }
}
