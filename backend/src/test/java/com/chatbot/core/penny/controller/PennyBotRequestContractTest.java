package com.chatbot.core.penny.controller;

import com.chatbot.core.penny.dto.AutoCreatePennyBotRequest;
import com.chatbot.core.penny.dto.CreatePennyBotApiKeyRequest;
import com.chatbot.core.penny.dto.CreatePennyBotRequest;
import com.chatbot.core.penny.dto.PennyBotChatRequest;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class PennyBotRequestContractTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void createRequestPreservesMissingDefaultsAndExplicitNulls() throws Exception {
        CreatePennyBotRequest defaults = objectMapper.readValue("{}", CreatePennyBotRequest.class);
        CreatePennyBotRequest populated = objectMapper.readValue(
                "{\"botName\":\"Support\",\"botType\":\"SUPPORT\",\"botDescription\":\"Customer support\"}",
                CreatePennyBotRequest.class);

        assertEquals("CUSTOMER_SERVICE", defaults.getBotType());
        assertEquals("", defaults.getBotDescription());
        assertEquals("Support", populated.getBotName());
        assertEquals("SUPPORT", populated.getBotType());
        assertEquals("Customer support", populated.getBotDescription());

        CreatePennyBotRequest explicitNulls = objectMapper.readValue(
                "{\"botName\":\"Support\",\"botType\":null,\"botDescription\":null}",
                CreatePennyBotRequest.class);

        assertEquals("Support", explicitNulls.getBotName());
        assertNull(explicitNulls.getBotType());
        assertNull(explicitNulls.getBotDescription());
    }

    @Test
    void autoCreateRequestKeepsPageIdField() throws Exception {
        AutoCreatePennyBotRequest request = objectMapper.readValue(
                "{\"pageId\":\"page-123\",\"tenantKey\":\"ignored\"}",
                AutoCreatePennyBotRequest.class);

        assertEquals("page-123", request.pageId());
    }

    @Test
    void apiKeyRequestKeepsOptionalName() throws Exception {
        CreatePennyBotApiKeyRequest namedRequest = objectMapper.readValue(
                "{\"name\":\"frontend\",\"ignored\":\"value\"}",
                CreatePennyBotApiKeyRequest.class);
        CreatePennyBotApiKeyRequest unnamedRequest = objectMapper.readValue(
                "{}", CreatePennyBotApiKeyRequest.class);

        assertEquals("frontend", namedRequest.name());
        assertNull(unnamedRequest.name());
    }

    @Test
    void chatRequestsKeepConsumedFieldsAndIgnoreMiddlewareExtras() throws Exception {
        PennyBotChatRequest privateRequest = objectMapper.readValue(
                "{\"message\":\"hello\",\"testMode\":\"true\"}", PennyBotChatRequest.class);
        PennyBotChatRequest publicRequest = objectMapper.readValue(
                "{\"message\":\"hello\",\"userId\":\"public-user\",\"platform\":\"web\",\"botId\":\"bot-1\"}",
                PennyBotChatRequest.class);

        assertEquals("hello", privateRequest.message());
        assertEquals("true", privateRequest.testMode());
        assertEquals("hello", publicRequest.message());
        assertNull(publicRequest.testMode());
    }
}
