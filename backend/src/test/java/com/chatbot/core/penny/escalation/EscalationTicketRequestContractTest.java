package com.chatbot.core.penny.escalation;

import com.chatbot.config.JacksonConfig;
import com.chatbot.core.penny.escalation.dto.AssignEscalationTicketRequest;
import com.chatbot.core.penny.escalation.dto.EscalationTicketResponse;
import com.chatbot.core.penny.escalation.dto.ResolveEscalationTicketRequest;
import com.chatbot.core.penny.escalation.mapper.EscalationTicketMapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class EscalationTicketRequestContractTest {

    private final ObjectMapper objectMapper = new JacksonConfig().objectMapper();

    @Test
    void assignmentKeepsAgentIdFieldAndRejectsBlankBeforeRepository() throws Exception {
        EscalationTicketRepository repository = mock(EscalationTicketRepository.class);
        EscalationTicketController controller = new EscalationTicketController(
                repository, new EscalationTicketMapper());
        UUID botId = UUID.randomUUID();
        UUID ticketId = UUID.randomUUID();
        EscalationTicket ticket = EscalationTicket.builder().botId(botId).build();
        when(repository.findById(ticketId)).thenReturn(Optional.of(ticket));
        when(repository.save(ticket)).thenReturn(ticket);
        AssignEscalationTicketRequest request = objectMapper.readValue(
                "{\"agentId\":\"agent-7\"}", AssignEscalationTicketRequest.class);

        ResponseEntity<com.chatbot.shared.dto.ApiResponse<EscalationTicketResponse>> response =
                controller.assignTicket(botId, ticketId, request);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals("ASSIGNED", ticket.getStatus());
        assertEquals("agent-7", ticket.getAssignedAgentId());
        verify(repository).save(ticket);

        EscalationTicketRepository emptyRepository = mock(EscalationTicketRepository.class);
        EscalationTicketController emptyController = new EscalationTicketController(
                emptyRepository, new EscalationTicketMapper());
        ResponseEntity<com.chatbot.shared.dto.ApiResponse<EscalationTicketResponse>> rejected =
                emptyController.assignTicket(botId, ticketId, new AssignEscalationTicketRequest(" "));

        assertEquals(HttpStatus.BAD_REQUEST, rejected.getStatusCode());
        verifyNoInteractions(emptyRepository);
    }

    @Test
    void resolutionPreservesOptionalNotes() throws Exception {
        EscalationTicketRepository repository = mock(EscalationTicketRepository.class);
        EscalationTicketController controller = new EscalationTicketController(
                repository, new EscalationTicketMapper());
        UUID botId = UUID.randomUUID();
        UUID ticketId = UUID.randomUUID();
        EscalationTicket ticket = EscalationTicket.builder().botId(botId).build();
        when(repository.findById(ticketId)).thenReturn(Optional.of(ticket));
        when(repository.save(ticket)).thenReturn(ticket);
        ResolveEscalationTicketRequest request = objectMapper.readValue(
                "{\"notes\":\"Resolved with customer\"}", ResolveEscalationTicketRequest.class);

        ResponseEntity<com.chatbot.shared.dto.ApiResponse<EscalationTicketResponse>> response =
                controller.resolveTicket(botId, ticketId, request);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals("Resolved with customer", ticket.getResolutionNotes());
        ResolveEscalationTicketRequest requestWithoutNotes = objectMapper.readValue(
                "{}", ResolveEscalationTicketRequest.class);

        ResponseEntity<com.chatbot.shared.dto.ApiResponse<EscalationTicketResponse>> responseWithoutNotes =
                controller.resolveTicket(botId, ticketId, requestWithoutNotes);

        assertEquals(HttpStatus.OK, responseWithoutNotes.getStatusCode());
        assertNull(ticket.getResolutionNotes());
        verify(repository, org.mockito.Mockito.times(2)).save(ticket);
    }
}
