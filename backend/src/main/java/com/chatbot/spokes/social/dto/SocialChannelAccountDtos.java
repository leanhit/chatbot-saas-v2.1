package com.chatbot.spokes.social.dto;

import com.chatbot.spokes.social.model.SocialChannelAccount;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;
import java.util.UUID;

public final class SocialChannelAccountDtos {
    private SocialChannelAccountDtos() {}

    public record CreateRequest(
            @NotNull SocialChannelAccount.Channel channel,
            @NotBlank @Size(max = 200) String externalAccountId,
            UUID botId,
            @NotBlank @Size(max = 4096) String accessToken,
            @Size(max = 4096) String refreshToken,
            @Size(max = 4096) String webhookSecret,
            LocalDateTime tokenExpiresAt
    ) {}

    public record RotateRequest(
            @NotBlank @Size(max = 4096) String accessToken,
            @Size(max = 4096) String refreshToken,
            @Size(max = 4096) String webhookSecret,
            LocalDateTime tokenExpiresAt
    ) {}

    public record Response(
            UUID id,
            SocialChannelAccount.Channel channel,
            String externalAccountId,
            UUID botId,
            LocalDateTime tokenExpiresAt,
            Boolean active,
            LocalDateTime revokedAt,
            LocalDateTime createdAt,
            LocalDateTime updatedAt,
            boolean accessTokenConfigured,
            boolean refreshTokenConfigured,
            boolean webhookSecretConfigured
    ) {}
}
