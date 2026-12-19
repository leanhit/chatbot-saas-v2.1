package com.chatbot.core.penny.rules;

import com.chatbot.core.penny.rules.dto.ToggleCustomLogicRequest;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class CustomLogicRequestContractTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void toggleRequestPreservesFalseAndMissingEnabled() throws Exception {
        ToggleCustomLogicRequest disabled = objectMapper.readValue(
                "{\"enabled\":false,\"ignored\":true}", ToggleCustomLogicRequest.class);
        ToggleCustomLogicRequest missing = objectMapper.readValue(
                "{}", ToggleCustomLogicRequest.class);

        assertEquals(Boolean.FALSE, disabled.enabled());
        assertNull(missing.enabled());
    }
}
