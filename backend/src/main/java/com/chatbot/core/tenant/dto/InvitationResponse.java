package com.chatbot.core.tenant.dto;

import lombok.Builder;

@Builder
public record InvitationResponse(
        String email,
        String status
) {}
