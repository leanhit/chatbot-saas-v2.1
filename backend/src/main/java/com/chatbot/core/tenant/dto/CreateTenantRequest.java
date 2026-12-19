package com.chatbot.core.tenant.dto;

import lombok.Builder;
import com.chatbot.core.tenant.model.TenantVisibility;
import jakarta.validation.constraints.NotBlank;

@Builder
public record CreateTenantRequest(
        @NotBlank
        String name,
        TenantVisibility visibility
) {}
