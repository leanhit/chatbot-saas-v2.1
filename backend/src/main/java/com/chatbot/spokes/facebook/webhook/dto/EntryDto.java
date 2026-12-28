package com.chatbot.spokes.facebook.webhook.dto;


import java.util.List;

public record EntryDto(
        String id,
        Long time,
        List<MessagingDto> messaging
) {}
