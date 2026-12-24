package com.chatbot.core.tenant.profile.service;

import com.chatbot.core.tenant.repository.TenantRepository;
import com.chatbot.core.tenant.profile.dto.TenantProfileRequest;
import com.chatbot.core.tenant.profile.dto.TenantProfileResponse;
import com.chatbot.core.tenant.profile.model.TenantProfile;
import com.chatbot.core.tenant.profile.repository.TenantProfileRepository;
import com.chatbot.core.tenant.profile.mapper.TenantProfileMapper;
import com.chatbot.shared.storage.StorageService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.cache.annotation.Caching;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.stream.Collectors;
import java.util.List;
import java.util.Optional;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.multipart.MultipartFile;

import java.util.Collections;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
public class TenantProfileService {

    private final TenantProfileRepository profileRepo;
    private final TenantRepository tenantRepo;
    private final StorageService storageService;
    private final TenantProfileMapper tenantProfileMapper;

    private String getCurrentUserEmail() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.isAuthenticated() && !"anonymousUser".equals(auth.getPrincipal())) {
            return auth.getName();
        }
        return "system";
    }

    @Cacheable(value = "tenant-profiles", key = "#tenantId", unless = "#result == null")
    @Transactional(readOnly = true, transactionManager = "tenantTransactionManager")
    public TenantProfileResponse getProfile(Long tenantId) {
        // Check if tenant exists
        if (!tenantRepo.existsById(tenantId)) {
            throw new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "Không tìm thấy tenant với ID: " + tenantId
            );
        }

        // Get profile or throw 404 if not found
        return profileRepo.findById(tenantId)
            .map(tenantProfileMapper::toResponse)
            .orElseThrow(() -> new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "Chưa có thông tin hồ sơ cho tenant này. Vui lòng tạo hồ sơ trước."
            ));
    }

    @Caching(evict = {
        @CacheEvict(value = "tenant-profiles", key = "#tenantId"),
        @CacheEvict(value = "tenant-profiles-batch", allEntries = true)
    })
    @Transactional(transactionManager = "tenantTransactionManager")
    public TenantProfileResponse upsertProfile(
            Long tenantId,
            TenantProfileRequest req
    ) {
        log.info("[TenantProfileService] ===== START upsertProfile: tenantId={}", tenantId);
        log.info("[TenantProfileService] Request: description={}, primaryColor={}", req.description(), req.primaryColor());

        // Check if tenant exists
        if (!tenantRepo.existsById(tenantId)) {
            throw new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "Không tìm thấy tenant với ID: " + tenantId
            );
        }

        TenantProfile profile = profileRepo.findById(tenantId)
                .orElseGet(() -> {
                    log.info("[TenantProfileService] Creating new profile for tenant: {}", tenantId);
                    // Insert directly using native query to avoid detached entity issues with @MapsId
                    profileRepo.insertProfile(tenantId);
                    // Now fetch the newly created profile
                    return profileRepo.findById(tenantId).orElseThrow();
                });

        log.info("[TenantProfileService] Profile: id={}, existing={}", profile.getId(), profile.getId() != null);

        // update fields only if not null (preserve existing values)
        if (req.description() != null) {
            profile.setDescription(req.description());
        }
        if (req.industry() != null) {
            profile.setIndustry(req.industry());
        }
        if (req.plan() != null) {
            profile.setPlan(req.plan());
        }
        if (req.companySize() != null) {
            profile.setCompanySize(req.companySize());
        }
        if (req.legalName() != null) {
            profile.setLegalName(req.legalName());
        }
        if (req.taxCode() != null) {
            profile.setTaxCode(req.taxCode());
        }
        if (req.contactEmail() != null) {
            profile.setContactEmail(req.contactEmail());
        }
        if (req.contactPhone() != null) {
            profile.setContactPhone(req.contactPhone());
        }
        if (req.logoUrl() != null) {
            profile.setLogoUrl(req.logoUrl());
        }
        if (req.faviconUrl() != null) {
            profile.setFaviconUrl(req.faviconUrl());
        }
        if (req.primaryColor() != null) {
            profile.setPrimaryColor(req.primaryColor());
        }

        log.info("[TenantProfileService] Saving profile...");
        // Use repository save method - the profile is now managed after fetch
        TenantProfile savedProfile = profileRepo.save(profile);
        log.info("[TenantProfileService] Profile saved successfully");

        TenantProfileResponse response = tenantProfileMapper.toResponse(savedProfile);
        log.info("[TenantProfileService] ===== END upsertProfile successfully");
        return response;
    }

    @Caching(evict = {
        @CacheEvict(value = "tenant-profiles", key = "#tenantId"),
        @CacheEvict(value = "tenant-profiles-batch", allEntries = true)
    })
    @Transactional(transactionManager = "tenantTransactionManager", rollbackFor = Exception.class)
    public TenantProfileResponse updateLogo(Long tenantId, MultipartFile file) {
        try {
            log.info("🔄 [LOGO START] Starting logo update for tenantId: {}, fileName: {}, fileSize: {}", 
                    tenantId, file.getOriginalFilename(), file.getSize());

            String logoUrl = storageService.uploadTenantLogo(tenantId, getCurrentUserEmail(), file);
            log.info("✅ [UPLOAD] File uploaded successfully to: {}", logoUrl);

            TenantProfileRequest profileRequest = TenantProfileRequest.builder()
                    .logoUrl(logoUrl)
                    .build();
            
            TenantProfileResponse response = upsertProfile(tenantId, profileRequest);
            log.info("✅ [LOGO SUCCESS] Logo updated successfully for tenantId: {}, logoUrl: {}", tenantId, logoUrl);
            
            return response;

        } catch (Exception e) {
            log.error("❌ [LOGO ERROR] Failed to update tenant logo for tenantId {}: {}", tenantId, e.getMessage(), e);
            throw new com.chatbot.shared.exceptions.BaseException(com.chatbot.shared.exceptions.ErrorCode.CANNOT_UPDATE_LOGO, "Cannot update tenant logo: " + e.getMessage(), e);
        }
    }

    @Cacheable(value = "tenant-profiles-batch", key = "#tenantIds.toString()",
            unless = "#result == null || #result.isEmpty()")
    public Map<Long, TenantProfileResponse> getProfilesByTenantIds(List<Long> tenantIds) {
        if (tenantIds == null || tenantIds.isEmpty()) return Collections.emptyMap();
        
        return profileRepo.findByTenantIdIn(tenantIds)
                .stream()
                .map(tenantProfileMapper::toResponse)
                .collect(Collectors.toMap(
                    TenantProfileResponse::tenantId,
                    profile -> profile,
                    (existing, replacement) -> existing
                ));
    }
}
