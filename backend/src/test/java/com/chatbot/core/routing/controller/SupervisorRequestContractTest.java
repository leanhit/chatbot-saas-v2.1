package com.chatbot.core.routing.controller;

import com.chatbot.core.routing.dto.EndSupervisorSessionRequest;
import com.chatbot.core.routing.dto.SendSupervisorWhisperRequest;
import com.chatbot.core.routing.dto.SupervisorTakeoverRequest;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SupervisorRequestContractTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void whisperAndTakeoverRequestsPreservePayloadAndDefault() throws Exception {
        SendSupervisorWhisperRequest whisper = objectMapper.readValue(
                "{\"content\":\"Please review this reply\",\"unused\":true}",
                SendSupervisorWhisperRequest.class);
        SupervisorTakeoverRequest takeover = objectMapper.readValue(
                "{\"supervisorId\":7,\"conversationId\":12}",
                SupervisorTakeoverRequest.class);
        SupervisorTakeoverRequest explicitNullType = objectMapper.readValue(
                "{\"sessionType\":null}", SupervisorTakeoverRequest.class);

        assertEquals("Please review this reply", whisper.content());
        assertEquals(7L, takeover.getSupervisorId());
        assertEquals(12L, takeover.getConversationId());
        assertEquals("TAKEOVER", takeover.getSessionType());
        assertNull(explicitNullType.getSessionType());
    }

    @Test
    void endSessionRequestDistinguishesMissingRatingFromExplicitNull() throws Exception {
        EndSupervisorSessionRequest missing = objectMapper.readValue(
                "{\"notes\":\"done\"}", EndSupervisorSessionRequest.class);
        EndSupervisorSessionRequest explicitNull = objectMapper.readValue(
                "{\"rating\":null}", EndSupervisorSessionRequest.class);
        EndSupervisorSessionRequest rated = objectMapper.readValue(
                "{\"rating\":4.8}", EndSupervisorSessionRequest.class);

        assertEquals("done", missing.getNotes());
        assertFalse(missing.isRatingPresent());
        assertTrue(explicitNull.isRatingPresent());
        assertNull(explicitNull.getRating());
        assertEquals(4, ((Number) rated.getRating()).intValue());
    }
}
