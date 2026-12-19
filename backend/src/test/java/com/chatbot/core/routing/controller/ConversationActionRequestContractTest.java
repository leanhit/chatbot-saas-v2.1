package com.chatbot.core.routing.controller;

import com.chatbot.core.routing.dto.AssignConversationRequest;
import com.chatbot.core.routing.dto.RejectTransferRequest;
import com.chatbot.core.routing.dto.TransferConversationRequest;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class ConversationActionRequestContractTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void assignmentKeepsConversationAgentAndOptionalReason() throws Exception {
        AssignConversationRequest request = objectMapper.readValue(
                "{\"conversationId\":12,\"agentId\":34,\"reason\":\"balance workload\",\"extra\":true}",
                AssignConversationRequest.class);

        assertEquals(12L, request.conversationId());
        assertEquals(34L, request.agentId());
        assertEquals("balance workload", request.reason());
    }

    @Test
    void transferAndRejectionKeepTheirJsonFields() throws Exception {
        TransferConversationRequest transfer = objectMapper.readValue(
                "{\"conversationId\":12,\"fromAgentId\":34,\"toAgentId\":56}",
                TransferConversationRequest.class);
        RejectTransferRequest noReason = objectMapper.readValue(
                "{}", RejectTransferRequest.class);

        assertEquals(12L, transfer.conversationId());
        assertEquals(34L, transfer.fromAgentId());
        assertEquals(56L, transfer.toAgentId());
        assertNull(transfer.reason());
        assertNull(noReason.reason());
    }
}
