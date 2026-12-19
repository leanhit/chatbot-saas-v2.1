package com.chatbot.shared.location.dto;

/**
 * Ward response DTO (record).
 */
public record WardResponse(
        String code,
        String name,
        String nameEn,
        String fullName,
        String fullNameEn,
        String codeName,
        String districtCode,
        String administrativeUnit,
        String administrativeUnitUri
) {}
