package com.chatbot.core.identity.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Builder;
import com.chatbot.core.user.model.SystemRole;

@Builder
public record ChangeRoleRequest(
        @NotNull
        Long userId,
        @NotNull
        SystemRole newRole
) {}
