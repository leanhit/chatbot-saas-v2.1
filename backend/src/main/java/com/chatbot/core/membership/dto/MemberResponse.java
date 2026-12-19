package com.chatbot.core.membership.dto;

import lombok.Builder;
import com.chatbot.core.membership.model.MembershipStatus;
import com.chatbot.core.membership.model.TenantRole;
import java.time.LocalDateTime;

@Builder
public record MemberResponse(
        Long id,
        Long userId,
        String email,
        String name,
        String avatar,
        TenantRole role,
        MembershipStatus status,
        LocalDateTime joinedAt,
        LocalDateTime requestedAt
) {}
