package com.chatbot.core.tenant.dto;

import lombok.Builder;

@Builder
public record TenantContactInfoRequest(
        String email,
        String phone,
        String website
) {}
