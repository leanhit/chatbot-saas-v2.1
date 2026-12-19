package com.chatbot.shared.address.dto;

import com.chatbot.shared.address.model.OwnerType;
import lombok.Builder;

@Builder
public record AddressDetailResponse(
        Long id,
        OwnerType ownerType,
        Long ownerId,
        String houseNumber,
        String street,
        String ward,
        String district,
        String province,
        String country,
        String fullAddress
) {}
