package com.chatbot.core.membership.dto;

import lombok.Builder;

@Builder
public record BulkInviteResult(
        String email,
        String status
) {}
