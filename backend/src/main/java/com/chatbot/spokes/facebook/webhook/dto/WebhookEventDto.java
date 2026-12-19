package com.chatbot.spokes.facebook.webhook.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Builder;

import java.util.List;

public record WebhookEventDto(
        @JsonProperty("object")
        String object,
        List<EntryDto> entry
) {}
