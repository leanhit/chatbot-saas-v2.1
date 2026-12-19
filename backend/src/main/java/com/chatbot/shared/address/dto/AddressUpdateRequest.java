package com.chatbot.shared.address.dto;

public record AddressUpdateRequest(
        String street,
        String houseNumber,
        String ward,
        String district,
        String province,
        String country
) {}
