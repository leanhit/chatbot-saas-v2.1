package com.chatbot.core.tenant.professional.mapper;

import com.chatbot.core.tenant.professional.dto.TenantProfessionalRequest;
import com.chatbot.core.tenant.professional.dto.TenantProfessionalResponse;
import com.chatbot.shared.utils.DateUtils;
import com.chatbot.core.tenant.professional.model.TenantProfessional;
import org.springframework.stereotype.Component;

@Component
public class TenantProfessionalMapper {

    public TenantProfessionalResponse toResponse(TenantProfessional professional) {
        if (professional == null) {
            return null;
        }

        return TenantProfessionalResponse.builder()
                .id(professional.getId())
                .tenantId(professional.getTenant() != null ? professional.getTenant().getId() : null)
                .jobTitle(professional.getJobTitle())
                .department(professional.getDepartment())
                .company(professional.getCompany())
                .linkedinUrl(professional.getLinkedinUrl())
                .website(professional.getWebsite())
                .location(professional.getLocation())
                .skills(professional.getSkills())
                .experience(professional.getExperience())
                .education(professional.getEducation())
                .certifications(professional.getCertifications())
                .languages(professional.getLanguages())
                .availability(professional.getAvailability())
                .hourlyRate(professional.getHourlyRate())
                .portfolioUrl(professional.getPortfolioUrl())
                .createdAt(DateUtils.toInstant(professional.getCreatedAt()))
                .updatedAt(DateUtils.toInstant(professional.getUpdatedAt()))
                .build();
    }

    public TenantProfessional toEntity(TenantProfessionalRequest request, Long tenantId) {
        if (request == null) {
            return null;
        }

        return TenantProfessional.builder()
                .jobTitle(request.jobTitle())
                .department(request.department())
                .company(request.company())
                .linkedinUrl(request.linkedinUrl())
                .website(request.website())
                .location(request.location())
                .skills(request.skills())
                .experience(request.experience())
                .education(request.education())
                .certifications(request.certifications())
                .languages(request.languages())
                .availability(request.availability())
                .hourlyRate(request.hourlyRate())
                .portfolioUrl(request.portfolioUrl())
                // tenant will be set separately
                .build();
    }
}
