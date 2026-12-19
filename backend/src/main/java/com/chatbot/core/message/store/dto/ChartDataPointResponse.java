package com.chatbot.core.message.store.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record ChartDataPointResponse(
        String label,
        Long value,
        String date
) {}
