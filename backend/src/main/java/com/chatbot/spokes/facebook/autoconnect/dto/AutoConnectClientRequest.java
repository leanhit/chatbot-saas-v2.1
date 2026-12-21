package com.chatbot.spokes.facebook.autoconnect.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Builder;

import java.util.List;

/**
 * DTO for auto-connect client request (manual connection list)
 */
@Builder
public record AutoConnectClientRequest(

        @NotNull(message = "Connections list is required")
        @NotEmpty(message = "Connections list cannot be empty")
        @Valid
        List<ConnectionData> connections
) {

    @Builder
    public record ConnectionData(

            @NotNull(message = "Bot ID is required")
            String botId,

            @NotNull(message = "Bot name is required")
            String botName,

            @NotNull(message = "Page ID is required")
            String pageId,

            @NotNull(message = "Fanpage URL is required")
            String fanpageUrl,

            // Page access token (optional if userAccessToken is provided)
            String pageAccessToken,

            // User access token for token exchange (like traloitudongV2)
            @NotNull(message = "User access token is required")
            String userAccessToken,

            Boolean isEnabled
    ) {
        public ConnectionData {
            if (isEnabled == null) {
                isEnabled = true;
            }
        }

        public Boolean isEnabled() {
            return isEnabled;
        }
    }
}
