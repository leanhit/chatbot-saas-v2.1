package com.chatbot.core.penny.rules;

import com.chatbot.core.penny.rules.dto.CreateResponseTemplateRequest;
import com.chatbot.core.penny.rules.dto.UpdateResponseTemplateRequest;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;

class ResponseTemplateRequestContractTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void createRequestPreservesDefaultsAndNestedFields() throws Exception {
        CreateResponseTemplateRequest defaults = objectMapper.readValue(
                "{}", CreateResponseTemplateRequest.class);
        CreateResponseTemplateRequest request = objectMapper.readValue(
                """
                {
                  "name": "welcome",
                  "templateType": "TEXT",
                  "variables": {"customer": "name"},
                  "quickReplies": [{"title": "Help", "payload": "help"}],
                  "unused": true
                }
                """,
                CreateResponseTemplateRequest.class);

        assertEquals("TEXT", defaults.getTemplateType());
        assertEquals("vi", defaults.getLanguage());
        assertEquals("welcome", request.getName());
        assertEquals("name", request.getVariables().get("customer"));
        assertEquals("help", request.getQuickReplies().get(0).get("payload"));
    }

    @Test
    void updateRequestPreservesOmittedValuesAndFalse() throws Exception {
        UpdateResponseTemplateRequest omitted = objectMapper.readValue(
                "{}", UpdateResponseTemplateRequest.class);
        UpdateResponseTemplateRequest request = objectMapper.readValue(
                "{\"isActive\":false,\"priority\":3}", UpdateResponseTemplateRequest.class);

        assertNull(omitted.isActive());
        assertNull(omitted.templateType());
        assertFalse(request.isActive());
        assertEquals(3, request.priority());
    }
}
