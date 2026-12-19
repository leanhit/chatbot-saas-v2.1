package com.chatbot.core.tenant.mapper;

import com.chatbot.core.payment.plan.model.Package;
import com.chatbot.core.tenant.dto.TenantPackageInfo;
import com.chatbot.shared.utils.DateUtils;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * Mapping package info → TenantPackageInfo.
 */
@Component
public class TenantPackageInfoMapper {

    public TenantPackageInfo toResponse(Long tenantId, Package packageInfo,
                                        LocalDateTime activatedAt, LocalDateTime expiresAt) {
        if (packageInfo == null) {
            return TenantPackageInfo.builder()
                    .tenantId(tenantId)
                    .packageInfo(null)
                    .packageActivatedAt(DateUtils.toInstant(activatedAt))
                    .packageExpiresAt(null)
                    .expiresAtDisplay("N/A")
                    .isExpired(false)
                    .isFree(true)
                    .build();
        }

        boolean isFree = "free".equals(packageInfo.getPackageId()) || packageInfo.getPrice().doubleValue() == 0;
        boolean isExpired = !isFree && expiresAt != null && expiresAt.isBefore(DateUtils.nowUtcLocalDateTime());

        return TenantPackageInfo.builder()
                .tenantId(tenantId)
                .packageInfo(packageInfo)
                .packageActivatedAt(DateUtils.toInstant(activatedAt))
                .packageExpiresAt(DateUtils.toInstant(expiresAt))
                .expiresAtDisplay(isFree ? "N/A" : (expiresAt != null ? expiresAt.toString() : "N/A"))
                .isExpired(isExpired)
                .isFree(isFree)
                .build();
    }
}
