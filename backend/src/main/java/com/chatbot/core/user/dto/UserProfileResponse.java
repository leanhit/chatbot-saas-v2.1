package com.chatbot.core.user.dto;

import lombok.Builder;

/**
 * User Profile Response DTO
 */
@Builder
public record UserProfileResponse(
        Long id,
        String email,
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
