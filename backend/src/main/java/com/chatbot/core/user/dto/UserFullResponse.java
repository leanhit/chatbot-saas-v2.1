package com.chatbot.core.user.dto;

import com.chatbot.shared.address.dto.AddressDetailResponse;
import lombok.Builder;

import java.util.List;

/**
 * Full User Response DTO - Include profile and addresses
 */
@Builder
public record UserFullResponse(
        Long id,
        String email,
        String systemRole,
        Boolean isActive,
        UserProfile profile,
        List<AddressDetailResponse> addresses,
        Long userId,
        String fullName,
        String phoneNumber,
        String avatar,
        String gender,
        String bio,
        String jobTitle,
        String department,
        String company,
        String linkedinUrl,
        String website,
        String location,
        String skills,
        String experience,
        String education,
        String certifications,
        String languages,
        String availability,
        String hourlyRate,
        String portfolioUrl
) {
    @Builder
    public record UserProfile(
        Long userId,
        String fullName,
        String phoneNumber,
        String avatar,
        String gender,
        String bio,
        String jobTitle,
        String department,
        String company,
        String linkedinUrl,
        String website,
        String location,
        String skills,
        String experience,
        String education,
        String certifications,
        String languages,
        String availability,
        String hourlyRate,
        String portfolioUrl
    ) {}
}
