package com.chatbot.core.membership.dto;

import lombok.Builder;
import com.chatbot.core.membership.model.InvitationStatus;
import com.chatbot.core.membership.model.TenantRole;
import java.time.LocalDateTime;

@Builder
public record InvitationResponse(
        Long id,
        String name,
        String tenantName,
        String tenantKey,
        String email,
        TenantRole role,
        InvitationStatus status,
        LocalDateTime createdAt,
        LocalDateTime expiresAt,
        String invitedByName,
        String token
) {}
