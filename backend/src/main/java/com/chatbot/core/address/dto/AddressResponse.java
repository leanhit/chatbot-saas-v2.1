package com.chatbot.core.address.dto;
import lombok.Builder;

@Builder
public record AddressResponse(
        Long id,
        String fullAddress
) {}
