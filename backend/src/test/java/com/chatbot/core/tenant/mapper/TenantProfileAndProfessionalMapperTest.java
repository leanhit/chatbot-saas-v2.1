package com.chatbot.core.tenant.mapper;

import com.chatbot.core.tenant.model.Tenant;
import com.chatbot.core.tenant.profile.dto.TenantProfileResponse;
import com.chatbot.core.tenant.profile.mapper.TenantProfileMapper;
import com.chatbot.core.tenant.profile.model.TenantProfile;
import com.chatbot.core.tenant.professional.dto.TenantProfessionalRequest;
import com.chatbot.core.tenant.professional.dto.TenantProfessionalResponse;
import com.chatbot.core.tenant.professional.mapper.TenantProfessionalMapper;
import com.chatbot.core.tenant.professional.model.TenantProfessional;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class TenantProfileAndProfessionalMapperTest {

    @Test
    void mapsTenantProfileFields() {
        TenantProfile profile = TenantProfile.builder()
                .id(10L)
                .description("Acme")
                .industry("Technology")
                .plan("PRO")
                .companySize("51-200")
                .legalName("Acme LLC")
                .taxCode("TAX-10")
                .contactEmail("tenant@example.test")
                .contactPhone("+84000")
                .logoUrl("https://example.test/logo.png")
                .faviconUrl("https://example.test/favicon.png")
                .primaryColor("#123456")
                .build();

        TenantProfileResponse response = new TenantProfileMapper().toResponse(profile);

        assertEquals(10L, response.tenantId());
        assertEquals("Acme", response.description());
        assertEquals("Technology", response.industry());
        assertEquals("PRO", response.plan());
        assertEquals("TAX-10", response.taxCode());
        assertEquals("tenant@example.test", response.contactEmail());
        assertEquals("https://example.test/logo.png", response.logoUrl());
        assertEquals("#123456", response.primaryColor());
        assertNull(response.website());
        assertNull(new TenantProfileMapper().toResponse(null));
    }

    @Test
    void mapsTenantProfessionalRequestAndResponse() {
        Tenant tenant = Tenant.builder().id(10L).name("Acme").build();
        TenantProfessionalRequest request = TenantProfessionalRequest.builder()
                .jobTitle("Engineer")
                .department("IT")
                .company("Acme")
                .linkedinUrl("https://linkedin.test/acme")
                .website("https://example.test")
                .location("HCM")
                .skills("Java")
                .experience("5")
                .education("University")
                .certifications("AWS")
                .languages("vi,en")
                .availability("Available")
                .hourlyRate("100")
                .portfolioUrl("https://portfolio.test/acme")
                .build();

        TenantProfessionalMapper mapper = new TenantProfessionalMapper();
        TenantProfessional entity = mapper.toEntity(request, 10L);
        entity.setTenant(tenant);
        entity.setId(10L);
        entity.setCreatedAt(LocalDateTime.of(2026, 12, 17, 10, 0));
        entity.setUpdatedAt(LocalDateTime.of(2026, 12, 17, 11, 0));

        TenantProfessionalResponse response = mapper.toResponse(entity);

        assertEquals("Engineer", response.jobTitle());
        assertEquals("IT", response.department());
        assertEquals("Acme", response.company());
        assertEquals("Java", response.skills());
        assertEquals(10L, response.tenantId());
        assertNull(mapper.toResponse(null));
        assertNull(mapper.toEntity(null, 10L));
    }
}
