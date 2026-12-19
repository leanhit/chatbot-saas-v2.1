package com.chatbot.core.penny.rules;

import com.chatbot.core.penny.rules.dto.ImportCustomLogicRequest;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ImportCustomLogicRequestContractTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void importRequestTracksPresenceAndKeepsFlexibleRuleAndTemplateData() throws Exception {
        ImportCustomLogicRequest request = objectMapper.readValue(
                """
                {
                  "dryRun": true,
                  "strategy": "APPEND",
                  "rules": [{"name": "greeting", "conditions": {"message": "hi"}}],
                  "templates": [{"name": "welcome", "variables": {"user": "name"}}],
                  "unknown": "ignored"
                }
                """,
                ImportCustomLogicRequest.class);
        ImportCustomLogicRequest missing = objectMapper.readValue(
                "{}", ImportCustomLogicRequest.class);
        ImportCustomLogicRequest explicitNull = objectMapper.readValue(
                "{\"strategy\":null,\"rules\":null,\"templates\":null}",
                ImportCustomLogicRequest.class);

        assertTrue(request.getDryRun());
        assertEquals("APPEND", request.getStrategy());
        assertEquals("greeting", request.getRules().get(0).get("name"));
        assertEquals("welcome", request.getTemplates().get(0).get("name"));
        assertFalse(missing.isRulesPresent());
        assertFalse(missing.isStrategyPresent());
        assertNull(missing.getRules());
        assertTrue(explicitNull.isStrategyPresent());
        assertTrue(explicitNull.isRulesPresent());
        assertTrue(explicitNull.isTemplatesPresent());
        assertNull(explicitNull.getStrategy());
        assertNull(explicitNull.getRules());
        assertNull(explicitNull.getTemplates());
    }
}
