package com.chatbot.core.tenant.professional.service;

import com.chatbot.core.tenant.professional.dto.TenantProfessionalRequest;
import com.chatbot.core.tenant.professional.dto.TenantProfessionalResponse;
import com.chatbot.core.tenant.professional.mapper.TenantProfessionalMapper;
import com.chatbot.core.tenant.professional.model.TenantProfessional;
import com.chatbot.core.tenant.professional.repository.TenantProfessionalRepository;
import com.chatbot.core.tenant.model.Tenant;
import com.chatbot.core.tenant.repository.TenantRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional("tenantTransactionManager")
public class TenantProfessionalService {

    private final TenantProfessionalRepository tenantProfessionalRepository;
    private final TenantProfessionalMapper tenantProfessionalMapper;
    private final TenantRepository tenantRepository;

    public TenantProfessionalResponse getProfessional(Long tenantId) {
        TenantProfessional professional = tenantProfessionalRepository.findByTenantId(tenantId)
                .orElse(null);
        
        if (professional == null) {
            return null;
        }
        
        return tenantProfessionalMapper.toResponse(professional);
    }

    public TenantProfessionalResponse upsertProfessional(Long tenantId, TenantProfessionalRequest request) {
        Tenant tenant = tenantRepository.findById(tenantId)
                .orElseThrow(() -> new RuntimeException("Tenant not found with id: " + tenantId));

        TenantProfessional professional = tenantProfessionalRepository.findByTenantId(tenantId)
                .orElse(TenantProfessional.builder()
                        .tenant(tenant)
                        .build());

        // Update fields from request
        professional.setJobTitle(request.jobTitle());
        professional.setDepartment(request.department());
        professional.setCompany(request.company());
        professional.setLinkedinUrl(request.linkedinUrl());
        professional.setWebsite(request.website());
        professional.setLocation(request.location());
        professional.setSkills(request.skills());
        professional.setExperience(request.experience());
        professional.setEducation(request.education());
        professional.setCertifications(request.certifications());
        professional.setLanguages(request.languages());
        professional.setAvailability(request.availability());
        professional.setHourlyRate(request.hourlyRate());
        professional.setPortfolioUrl(request.portfolioUrl());

        professional = tenantProfessionalRepository.save(professional);
        return tenantProfessionalMapper.toResponse(professional);
    }

    public void deleteProfessional(Long tenantId) {
        tenantProfessionalRepository.deleteByTenantId(tenantId);
    }
}
