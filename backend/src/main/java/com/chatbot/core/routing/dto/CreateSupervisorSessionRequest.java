package com.chatbot.core.routing.dto;

import com.chatbot.core.routing.model.SupervisorSession;
import jakarta.validation.constraints.NotNull;
import lombok.Builder;

@Builder
public record CreateSupervisorSessionRequest(
        @NotNull(message = "Supervisor ID is required")
        Long supervisorId,
        @NotNull(message = "Conversation ID is required")
        Long conversationId,
        @NotNull(message = "Session type is required")
        SupervisorSession.SessionType sessionType,
        Long monitoredAgentId,
        Boolean isSilent,
        Boolean canIntervene,
        String notes
) {
    public CreateSupervisorSessionRequest {
        if (isSilent == null) {
            isSilent = true;
        }
        if (canIntervene == null) {
            canIntervene = false;
        }
    }
}
