package com.chatbot.core.license.mapper;

import com.chatbot.core.license.dto.DeviceBindingResponse;
import com.chatbot.core.license.dto.LicenseResponse;
import com.chatbot.core.license.model.DeviceBinding;
import com.chatbot.core.license.model.License;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.HashMap;

/**
 * Mapping License/DeviceBinding → response DTOs.
 */
@Component
public class LicenseMapper {

    public LicenseResponse toResponse(License license, String userEmail) {
        if (license == null) return null;
        return LicenseResponse.builder()
                .id(license.getId())
                .planName(license.getPlanName())
                .isActive(license.getIsActive())
                .expiresAt(license.getExpiresAt())
                .features(license.getFeatures() != null ? new ArrayList<>(license.getFeatures()) : null)
                .modules(license.getModules() != null ? new ArrayList<>(license.getModules()) : null)
                .limits(license.getLimits() != null ? new HashMap<>(license.getLimits()) : null)
                .createdAt(license.getCreatedAt())
                .updatedAt(license.getUpdatedAt())
                .exp(license.getExpiresAt() != null ? license.getExpiresAt().getEpochSecond() : null)
                .sub(license.getUserId() != null ? license.getUserId().toString() : null)
                .email(userEmail)
                .schemaVersion(1)
                .licenseId(null)
                .build();
    }

    public DeviceBindingResponse toResponse(DeviceBinding entity) {
        if (entity == null) return null;
        return DeviceBindingResponse.builder()
                .id(entity.getId())
                .userId(entity.getUserId())
                .deviceId(entity.getDeviceId())
                .deviceName(entity.getDeviceName())
                .status(entity.getStatus())
                .activatedAt(entity.getActivatedAt())
                .lastSeenAt(entity.getLastSeenAt())
                .build();
    }
}
