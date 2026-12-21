package com.chatbot.spokes.facebook.webhook.dto;

import jakarta.validation.constraints.NotBlank;

public record FacebookDedupReplayRequest(
        @NotBlank String pageId,
        @NotBlank String mid) {
}
