package com.chatbot.core.penny.rules;

import com.chatbot.core.penny.rules.dto.DiffCustomLogicRequest;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class CustomLogicDiffRequestContractTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void diffRequestKeepsVersionPayloadsAndAllowsControllerValidation() throws Exception {
        DiffCustomLogicRequest request = objectMapper.readValue(
                """
                {
                  "version1": {"rules": [{"name": "old"}]},
                  "version2": {"rules": [{"name": "new"}]},
                  "ignored": true
                }
                """,
                DiffCustomLogicRequest.class);
        DiffCustomLogicRequest missingVersion = objectMapper.readValue(
                "{\"version1\":{}}", DiffCustomLogicRequest.class);

        List<?> oldRules = (List<?>) request.version1().get("rules");
        List<?> newRules = (List<?>) request.version2().get("rules");
        assertEquals("old", ((Map<?, ?>) oldRules.get(0)).get("name"));
        assertEquals("new", ((Map<?, ?>) newRules.get(0)).get("name"));
        assertNull(missingVersion.version2());
    }
}
