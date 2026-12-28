package com.chatbot.core.membership.dto;

import lombok.Builder;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import java.util.List;

/**
 * Request payload for bulk tenant invitations (record).
 */
@Builder
public record BulkInvitationRequest(
        @NotEmpty(message = "Invitation list must not be empty")
        List<Invitation> invitations
) {
    @Builder
    public record Invitation(
            @Email(message = "Invalid email address")
            @NotBlank(message = "Email is required")
            String email,

            @NotBlank(message = "Role is required")
            String role
    ) {}
}
