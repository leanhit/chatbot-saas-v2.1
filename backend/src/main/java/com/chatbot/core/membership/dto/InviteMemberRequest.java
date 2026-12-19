package com.chatbot.core.membership.dto;

import lombok.Builder;
import com.chatbot.core.membership.model.TenantRole;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

@Builder
public record InviteMemberRequest(
        @NotBlank
        @Email
        String email,

        @NotNull
        TenantRole role,

        @Min(1)
        @Max(30)
        int expiryDays
) {
    public InviteMemberRequest {
        if (expiryDays == 0) {
            expiryDays = 7;
        }
    }
}
