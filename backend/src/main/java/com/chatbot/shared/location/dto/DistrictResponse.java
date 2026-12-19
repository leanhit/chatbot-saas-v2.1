package com.chatbot.shared.location.dto;

/**
 * District response DTO (record).
 */
public record DistrictResponse(
        String code,
        String name,
        String nameEn,
        String fullName,
        String fullNameEn,
        String codeName,
        String provinceCode,
        String administrativeUnit,
        String administrativeUnitUri
) {}
