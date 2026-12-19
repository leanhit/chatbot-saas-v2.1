package com.chatbot.core.penny.controller;

import com.chatbot.core.penny.dto.ImportPennyBotConfigRequest;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ImportPennyBotConfigRequestContractTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void importRequestKeepsTypedEnvelopeAndFlexibleNestedPayloads() throws Exception {
        ImportPennyBotConfigRequest request = objectMapper.readValue(
                """
                {
                  "version": "2.1",
                  "botConfig": {"systemPrompt": "Answer clearly"},
                  "rules": [{"name": "greeting", "priority": 2}],
                  "templates": [{"name": "welcome", "quickReplies": [{"title": "Help"}]}]
                }
                """,
                ImportPennyBotConfigRequest.class);

        assertEquals("Answer clearly", request.botConfig().get("systemPrompt"));
        assertEquals("greeting", request.rules().get(0).get("name"));
        assertEquals("welcome", request.templates().get(0).get("name"));
        assertEquals(List.of(Map.of("title", "Help")),
                request.templates().get(0).get("quickReplies"));
    }
}
