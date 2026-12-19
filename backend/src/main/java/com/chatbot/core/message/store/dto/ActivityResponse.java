package com.chatbot.core.message.store.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.LocalDateTime;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record ActivityResponse(
        String id,
        /** "conversation" | "takeover" | "bot_response" | "closed" | "connection" */
        String type,
        String title,
        String description,
        LocalDateTime timestamp
) {}
