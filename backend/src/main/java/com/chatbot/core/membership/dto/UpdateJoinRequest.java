package com.chatbot.core.membership.dto;

import lombok.Builder;
import com.chatbot.core.membership.model.MembershipStatus;
import jakarta.validation.constraints.NotNull;

@Builder
public record UpdateJoinRequest(
        @NotNull
        MembershipStatus status
) {}
