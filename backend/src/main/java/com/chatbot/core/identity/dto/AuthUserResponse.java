package com.chatbot.core.identity.dto;

import lombok.Builder;

@Builder
public record AuthUserResponse(
        Long id,
        String email,
        String systemRole
) {}
