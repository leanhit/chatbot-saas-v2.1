package com.chatbot.core.tenant.mapper;

import com.chatbot.core.tenant.dto.TenantDetailResponse;
import com.chatbot.core.tenant.dto.TenantResponse;
import com.chatbot.core.tenant.profile.dto.TenantProfileResponse;
import com.chatbot.shared.address.dto.AddressDetailResponse;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Mapping TenantResponse + profile/address → TenantDetailResponse.
 */
@Component
public class TenantDetailMapper {

    public TenantDetailResponse toResponse(TenantResponse tenant,
                                           TenantProfileResponse profile,
                                           AddressDetailResponse address) {
        if (tenant == null) return null;
        return build(tenant, profile, address);
    }

    public TenantDetailResponse toResponse(TenantResponse tenant,
                                           TenantProfileResponse profile,
                                           List<AddressDetailResponse> addresses) {
        return build(tenant, profile,
                addresses != null && !addresses.isEmpty() ? addresses.get(0) : null);
    }

    private TenantDetailResponse build(TenantResponse tenant,
                                       TenantProfileResponse profile,
                                       AddressDetailResponse address) {
        return new TenantDetailResponse(
                tenant.id(),
                tenant.tenantKey(),
                tenant.name(),
                tenant.status(),
                tenant.visibility(),
                tenant.expiresAt(),
                tenant.createdAt(),
                profile,
                address,
                tenant.currentPackageId(),
                tenant.currentPackageName(),
                tenant.packageActivatedAt()
        );
    }
}
