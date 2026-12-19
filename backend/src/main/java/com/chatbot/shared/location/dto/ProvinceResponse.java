package com.chatbot.shared.location.dto;

/**
 * Province response DTO (record).
 */
public record ProvinceResponse(
        String code,
        String name,
        String nameEn,
        String fullName,
        String fullNameEn,
        String codeName,
        String administrativeUnit,
        String administrativeUnitUri,
        String region,
        String regionUri
) {}
