package com.chatbot.core.membership.dto;

import lombok.Builder;
import com.chatbot.core.membership.model.TenantRole;
import jakarta.validation.constraints.NotNull;

@Builder
public record UpdateMemberRoleRequest(
        @NotNull
        TenantRole role
) {}
