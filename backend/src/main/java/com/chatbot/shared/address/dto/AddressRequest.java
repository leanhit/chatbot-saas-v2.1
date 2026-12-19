package com.chatbot.shared.address.dto;

import com.chatbot.shared.address.model.OwnerType;
import lombok.Builder;

import jakarta.validation.constraints.NotNull;

@Builder
public record AddressRequest(
        @NotNull
        OwnerType ownerType,
        @NotNull
        Long ownerId,
        String street,
        String houseNumber,
        String ward,
        String district,
        String province,
        String country
) {}
