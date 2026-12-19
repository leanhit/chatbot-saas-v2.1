package com.chatbot.core.user.dto;

import jakarta.validation.constraints.Size;
import lombok.Builder;

/**
 * User Request DTO - For updating user profile
 */
@Builder
public record UserRequest(
        @Size(max = 100)
        String fullName,
        @Size(max = 50)
        String phoneNumber,
        @Size(max = 10)
        String gender,
        @Size(max = 500)
        String bio,
        @Size(max = 500)
        String avatar,
        @Size(max = 100)
        String jobTitle,
        @Size(max = 100)
        String department,
        @Size(max = 100)
        String company,
        @Size(max = 500)
        String linkedinUrl,
        @Size(max = 500)
        String website,
        @Size(max = 200)
        String location,
        @Size(max = 1000)
        String skills,
        @Size(max = 1000)
        String experience,
        @Size(max = 500)
        String education,
        @Size(max = 500)
        String certifications,
        @Size(max = 255)
        String languages,
        @Size(max = 100)
        String availability,
        @Size(max = 50)
        String hourlyRate,
        @Size(max = 500)
        String portfolioUrl
) {}
