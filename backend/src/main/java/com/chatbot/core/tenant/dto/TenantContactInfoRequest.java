package com.chatbot.core.tenant.dto;

import lombok.Builder;
import jakarta.validation.constraints.Email;

@Builder
public record TenantContactInfoRequest(
        String email,
        String phone,
        String website
) {}
