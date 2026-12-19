package com.chatbot.spokes.marketplace.dto;

import com.chatbot.spokes.marketplace.model.MarketplaceChannelAccount;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;
import java.util.UUID;

public final class MarketplaceChannelAccountDtos {
    private MarketplaceChannelAccountDtos() {}

    public record CreateRequest(
            @NotNull MarketplaceChannelAccount.Provider provider,
            @NotBlank @Size(max = 200) String shopId,
            @NotBlank @Size(max = 200) String channelAccountId,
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
            MarketplaceChannelAccount.Provider provider,
            String shopId,
            String channelAccountId,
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
