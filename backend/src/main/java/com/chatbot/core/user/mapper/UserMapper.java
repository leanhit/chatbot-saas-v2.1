package com.chatbot.core.user.mapper;

import com.chatbot.core.user.dto.UserFullResponse;
import com.chatbot.core.user.dto.UserProfileResponse;
import com.chatbot.core.user.dto.UserSummaryResponse;
import com.chatbot.core.user.model.User;
import com.chatbot.core.user.profile.UserProfile;
import com.chatbot.shared.address.dto.AddressDetailResponse;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class UserMapper {

    public UserSummaryResponse toSummaryResponse(User user) {
        if (user == null) return null;
        return UserSummaryResponse.builder()
                .id(user.getId())
                .email(user.getEmail())
                .systemRole(user.getSystemRole() != null ? user.getSystemRole().name() : null)
                .isActive(user.getIsActive())
                .createdAt(user.getCreatedAt())
                .build();
    }

    public UserProfileResponse toProfileResponse(UserProfile profile) {
        if (profile == null) return null;
        return UserProfileResponse.builder()
                .id(profile.getId())
                .email(profile.getEmail())
                .fullName(profile.getFullName())
                .phoneNumber(profile.getPhoneNumber())
                .avatar(profile.getAvatar())
                .gender(profile.getGender())
                .bio(profile.getBio())
                .jobTitle(profile.getJobTitle())
                .department(profile.getDepartment())
                .company(profile.getCompany())
                .linkedinUrl(profile.getLinkedinUrl())
                .website(profile.getWebsite())
                .location(profile.getLocation())
                .skills(profile.getSkills())
                .experience(profile.getExperience())
                .education(profile.getEducation())
                .certifications(profile.getCertifications())
                .languages(profile.getLanguages())
                .availability(profile.getAvailability())
                .hourlyRate(profile.getHourlyRate())
                .portfolioUrl(profile.getPortfolioUrl())
                .build();
    }

    public UserFullResponse toFullResponse(User user, UserProfile profile, AddressDetailResponse address) {
        if (user == null) return null;
        UserFullResponse.UserProfile fullProfile = toFullProfile(profile, user.getId());
        return UserFullResponse.builder()
                .id(user.getId())
                .email(user.getEmail())
                .systemRole(user.getSystemRole() != null ? user.getSystemRole().name() : null)
                .isActive(user.getIsActive())
                .profile(fullProfile)
                .addresses(address != null ? List.of(address) : List.of())
                .userId(user.getId())
                .fullName(fullProfile != null ? fullProfile.fullName() : null)
                .phoneNumber(fullProfile != null ? fullProfile.phoneNumber() : null)
                .avatar(fullProfile != null ? fullProfile.avatar() : null)
                .gender(fullProfile != null ? fullProfile.gender() : null)
                .bio(fullProfile != null ? fullProfile.bio() : null)
                .jobTitle(fullProfile != null ? fullProfile.jobTitle() : null)
                .department(fullProfile != null ? fullProfile.department() : null)
                .company(fullProfile != null ? fullProfile.company() : null)
                .linkedinUrl(fullProfile != null ? fullProfile.linkedinUrl() : null)
                .website(fullProfile != null ? fullProfile.website() : null)
                .location(fullProfile != null ? fullProfile.location() : null)
                .skills(fullProfile != null ? fullProfile.skills() : null)
                .experience(fullProfile != null ? fullProfile.experience() : null)
                .education(fullProfile != null ? fullProfile.education() : null)
                .certifications(fullProfile != null ? fullProfile.certifications() : null)
                .languages(fullProfile != null ? fullProfile.languages() : null)
                .availability(fullProfile != null ? fullProfile.availability() : null)
                .hourlyRate(fullProfile != null ? fullProfile.hourlyRate() : null)
                .portfolioUrl(fullProfile != null ? fullProfile.portfolioUrl() : null)
                .build();
    }

    private UserFullResponse.UserProfile toFullProfile(UserProfile profile, Long userId) {
        if (profile == null) return null;
        return UserFullResponse.UserProfile.builder()
                .userId(userId)
                .fullName(profile.getFullName())
                .phoneNumber(profile.getPhoneNumber())
                .avatar(profile.getAvatar())
                .gender(profile.getGender())
                .bio(profile.getBio())
                .jobTitle(profile.getJobTitle())
                .department(profile.getDepartment())
                .company(profile.getCompany())
                .linkedinUrl(profile.getLinkedinUrl())
                .website(profile.getWebsite())
                .location(profile.getLocation())
                .skills(profile.getSkills())
                .experience(profile.getExperience())
                .education(profile.getEducation())
                .certifications(profile.getCertifications())
                .languages(profile.getLanguages())
                .availability(profile.getAvailability())
                .hourlyRate(profile.getHourlyRate())
                .portfolioUrl(profile.getPortfolioUrl())
                .build();
    }
}
