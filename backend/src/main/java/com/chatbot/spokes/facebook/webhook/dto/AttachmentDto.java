package com.chatbot.spokes.facebook.webhook.dto;

import lombok.Builder;

public record AttachmentDto(
        String type,
        PayloadDto payload
) {}
