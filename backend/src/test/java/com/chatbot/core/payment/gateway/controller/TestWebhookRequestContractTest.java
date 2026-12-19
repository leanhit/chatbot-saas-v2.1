package com.chatbot.core.payment.gateway.controller;

import com.chatbot.core.payment.gateway.dto.TestWebhookRequest;
import com.chatbot.core.payment.gateway.mapper.WebhookMapper;
import com.chatbot.core.payment.gateway.service.WebhookService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class TestWebhookRequestContractTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void testWebhookRequestKeepsOptionalUrl() throws Exception {
        TestWebhookRequest request = objectMapper.readValue(
                "{\"url\":\"https://hooks.example/test\",\"unused\":true}",
                TestWebhookRequest.class);
        TestWebhookRequest empty = objectMapper.readValue("{}", TestWebhookRequest.class);

        assertEquals("https://hooks.example/test", request.url());
        assertNull(empty.url());
    }

    @Test
    void testWebhookEndpointAcceptsMissingBody() throws Exception {
        WebhookController controller = new WebhookController(
                mock(WebhookService.class), mock(WebhookMapper.class));
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(controller).build();

        mockMvc.perform(post("/api/v1/webhooks/{id}/test", 42L))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value("42"))
                .andExpect(jsonPath("$.data.url").value(""));
    }
}
