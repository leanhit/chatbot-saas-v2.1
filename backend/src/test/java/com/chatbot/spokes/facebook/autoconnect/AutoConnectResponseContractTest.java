package com.chatbot.spokes.facebook.autoconnect;

import com.chatbot.spokes.facebook.autoconnect.dto.AutoConnectResponse;
import com.chatbot.spokes.facebook.autoconnect.dto.ConnectionError;
import com.chatbot.spokes.facebook.webhook.dto.EntryDto;
import com.chatbot.spokes.facebook.webhook.dto.WebhookEventDto;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AutoConnectResponseContractTest {

    @Test
    void preservesAutoConnectListsAndErrors() {
        ConnectionError error = new ConnectionError("Page A", "Webhook failed");
        AutoConnectResponse response = AutoConnectResponse.builder()
                .isSuccess(false)
                .message("Partially completed")
                .connectedPages(List.of("Page B"))
                .reactivatedPages(List.of("Page C"))
                .inactivePages(List.of("Page D"))
                .errors(List.of(error))
                .build();

        assertFalse(response.isSuccess());
        assertEquals("Partially completed", response.message());
        assertEquals(List.of("Page B"), response.connectedPages());
        assertEquals(List.of("Page C"), response.reactivatedPages());
        assertEquals(List.of("Page D"), response.inactivePages());
        assertEquals("Page A", response.errors().get(0).pageName());
        assertEquals("Webhook failed", response.errors().get(0).errorMessage());
    }

    @Test
    void preservesWebhookObjectPropertyJsonContract() throws Exception {
        WebhookEventDto event = new WebhookEventDto(
                "page",
                List.of(new EntryDto("page-1", 123456L, List.of()))
        );

        ObjectMapper objectMapper = new ObjectMapper();
        JsonNode json = objectMapper.valueToTree(event);

        assertTrue(json.has("object"));
        assertFalse(json.has("objectName"));
        assertEquals("page", json.path("object").asText());
        assertEquals("page-1", json.path("entry").get(0).path("id").asText());
        assertEquals(123456L, json.path("entry").get(0).path("time").asLong());
    }
}
