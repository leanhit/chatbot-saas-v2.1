package com.chatbot.core.user.mapper;

import com.chatbot.core.identity.model.SystemRole;
import com.chatbot.core.user.dto.UserFullResponse;
import com.chatbot.core.user.dto.UserProfileResponse;
import com.chatbot.core.user.dto.UserSummaryResponse;
import com.chatbot.core.user.model.User;
import com.chatbot.core.user.profile.UserProfile;
import com.chatbot.shared.address.dto.AddressDetailResponse;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UserMapperTest {

    private final UserMapper mapper = new UserMapper();

    @Test
    void mapsSummaryAndKeepsPasswordAndPrivateFieldsOut() {
        LocalDateTime createdAt = LocalDateTime.of(2026, 1, 2, 3, 4, 5);
        User user = User.builder()
                .id(10L)
                .email("user@example.test")
                .password("hashed-password")
                .systemRole(SystemRole.USER)
                .isActive(true)
                .build();
        user.setCreatedAt(createdAt);

        UserSummaryResponse response = mapper.toSummaryResponse(user);

        assertEquals(10L, response.id());
        assertEquals("user@example.test", response.email());
        assertEquals("USER", response.systemRole());
        assertEquals(true, response.isActive());
        assertEquals(createdAt, response.createdAt());
        assertNull(mapper.toSummaryResponse(null));
    }

    @Test
    void mapsProfileAndFullProfileWithAddress() {
        UserProfile profile = UserProfile.builder()
                .id(20L)
                .email("profile@example.test")
                .fullName("Alice")
                .phoneNumber("+84000")
                .avatar("avatar.png")
                .gender("F")
                .bio("Bio")
                .jobTitle("Engineer")
                .department("IT")
                .company("Acme")
                .linkedinUrl("https://linkedin.test/alice")
                .website("https://example.test")
                .location("HCM")
                .skills("Java")
                .experience("5 years")
                .education("University")
                .certifications("AWS")
                .languages("vi,en")
                .availability("Available")
                .hourlyRate("100")
                .portfolioUrl("https://portfolio.test/alice")
                .build();

        UserProfileResponse profileResponse = mapper.toProfileResponse(profile);
        assertEquals(20L, profileResponse.id());
        assertEquals("profile@example.test", profileResponse.email());
        assertEquals("Alice", profileResponse.fullName());
        assertEquals("Engineer", profileResponse.jobTitle());
        assertEquals("Java", profileResponse.skills());

        User user = User.builder()
                .id(10L)
                .email("user@example.test")
                .systemRole(SystemRole.ADMIN)
                .isActive(true)
                .build();
        AddressDetailResponse address = AddressDetailResponse.builder()
                .id(30L)
                .fullAddress("HCM")
                .build();

        UserFullResponse full = mapper.toFullResponse(user, profile, address);
        assertEquals(10L, full.id());
        assertEquals("ADMIN", full.systemRole());
        assertEquals(10L, full.userId());
        assertEquals(10L, full.profile().userId());
        assertEquals("Alice", full.fullName());
        assertEquals("Alice", full.profile().fullName());
        assertEquals("+84000", full.phoneNumber());
        assertEquals("avatar.png", full.avatar());
        assertEquals("F", full.gender());
        assertEquals("Bio", full.bio());
        assertEquals("Engineer", full.jobTitle());
        assertEquals("IT", full.department());
        assertEquals("Acme", full.company());
        assertEquals("https://linkedin.test/alice", full.linkedinUrl());
        assertEquals("https://example.test", full.website());
        assertEquals("HCM", full.location());
        assertEquals("Java", full.skills());
        assertEquals("5 years", full.experience());
        assertEquals("University", full.education());
        assertEquals("AWS", full.certifications());
        assertEquals("vi,en", full.languages());
        assertEquals("Available", full.availability());
        assertEquals("100", full.hourlyRate());
        assertEquals("https://portfolio.test/alice", full.portfolioUrl());
        assertEquals(1, full.addresses().size());
        assertEquals(address, full.addresses().get(0));

        UserFullResponse noAddress = mapper.toFullResponse(user, null, null);
        assertNull(noAddress.profile());
        assertEquals(10L, noAddress.userId());
        assertNull(noAddress.fullName());
        assertTrue(noAddress.addresses().isEmpty());
        assertNull(mapper.toFullResponse(null, profile, address));
        assertNull(mapper.toProfileResponse(null));
    }
}
