package com.chatbot.core.tenant.mapper;

import com.chatbot.core.tenant.dto.CreateTenantRequest;
import com.chatbot.core.tenant.dto.TenantResponse;
import com.chatbot.core.tenant.model.Tenant;
import com.chatbot.core.tenant.model.TenantStatus;
import com.chatbot.core.tenant.model.TenantVisibility;
import com.chatbot.core.tenant.profile.model.TenantProfile;
import com.chatbot.shared.utils.DateUtils;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.LocalDateTime;

/**
 * Mapper chuyển đổi Tenant entity ↔ DTO.
 * Là Spring @Component để có thể inject và mock trong test.
 */
@Component
public class TenantMapper {

    // Request → Entity
    public Tenant toEntity(CreateTenantRequest request, int trialDays) {
        return Tenant.builder()
                .name(request.name())
                .status(TenantStatus.ACTIVE)
                .visibility(request.visibility() != null ? request.visibility() : TenantVisibility.PUBLIC)
                // expiresAt is managed by TenantPackageService, not here
                .build();
    }

    // Entity → Response
    public TenantResponse toResponse(Tenant tenant) {
        if (tenant == null) return null;
        return TenantResponse.builder()
                .id(tenant.getId())
                .tenantKey(tenant.getTenantKey())
                .name(tenant.getName())
                .status(tenant.getStatus())
                .visibility(tenant.getVisibility())
                .expiresAt(toInstant(tenant.getExpiresAt()))
                .createdAt(toInstant(tenant.getCreatedAt()))
                .currentPackageId(tenant.getCurrentPackageId())
                // currentPackageName: lấy từ DB qua PackageService nếu cần.
                // Để tránh hardcode, trả về packageId — frontend tự resolve tên hiển thị.
                .currentPackageName(tenant.getCurrentPackageId())
                .packageActivatedAt(toInstant(tenant.getPackageActivatedAt()))
                .build();
    }

    // Entity → Response kèm Profile
    public TenantResponse toResponseWithProfile(Tenant tenant, TenantProfile profile) {
        if (tenant == null) return null;
        TenantResponse.TenantResponseBuilder builder = TenantResponse.builder()
                .id(tenant.getId())
                .tenantKey(tenant.getTenantKey())
                .name(tenant.getName())
                .status(tenant.getStatus())
                .visibility(tenant.getVisibility())
                .expiresAt(toInstant(tenant.getExpiresAt()))
                .createdAt(toInstant(tenant.getCreatedAt()))
                .currentPackageId(tenant.getCurrentPackageId())
                .currentPackageName(tenant.getCurrentPackageId())
                .packageActivatedAt(toInstant(tenant.getPackageActivatedAt()));

        if (profile != null) {
            builder.logoUrl(profile.getLogoUrl())
                   .contactEmail(profile.getContactEmail())
                   .contactPhone(profile.getContactPhone())
                   .website(profile.getWebsite());
        }

        return builder.build();
    }

    // Helper: LocalDateTime → Instant (UTC timezone)
    private Instant toInstant(LocalDateTime localDateTime) {
        return DateUtils.toInstant(localDateTime);
    }
}
