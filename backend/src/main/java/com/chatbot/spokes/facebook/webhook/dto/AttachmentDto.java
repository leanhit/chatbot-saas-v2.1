package com.chatbot.spokes.facebook.webhook.dto;


public record AttachmentDto(
        String type,
        PayloadDto payload
) {}
