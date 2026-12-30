package com.chatbot.core.license.service;

import com.chatbot.core.license.dto.CreateLicenseRequest;
import com.chatbot.core.license.dto.DeviceBindingResponse;
import com.chatbot.core.license.dto.LicenseResponse;
import com.chatbot.core.license.dto.UpdateLicenseRequest;
import com.chatbot.core.license.exception.LicenseException;
import com.chatbot.core.license.exception.LicenseNotFoundException;
import com.chatbot.core.license.model.DeviceBinding;
import com.chatbot.core.license.model.License;
import com.chatbot.core.license.repository.DeviceBindingRepository;
import com.chatbot.core.license.repository.LicenseRepository;
import com.chatbot.core.user.model.User;
import com.chatbot.core.user.service.UserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.cache.annotation.Caching;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;
import com.chatbot.shared.utils.DateUtils;

@Service
@RequiredArgsConstructor
@Slf4j
public class LicenseService {

    public static final int MAX_DEVICES_PER_USER = 3;

    private final LicenseRepository licenseRepository;
    private final DeviceBindingRepository deviceBindingRepository;
    private final UserService userService;
    private final com.chatbot.core.license.mapper.LicenseMapper licenseMapper;

    @Cacheable(value = "licenses", key = "#userId")
    public LicenseResponse getLicenseForUser(Long userId) {
        log.debug("Fetching license for user: {}", userId);
        
        Optional<License> licenseOpt = licenseRepository.findActiveLicenseByUserId(userId);
        
        if (licenseOpt.isEmpty()) {
            throw new LicenseNotFoundException("No active license found for user");
        }
        
        License license = licenseOpt.get();
        // Application-level join: fetch user by userId
        User user = userService.getUser(license.getUserId());
        
        // Check if license is still valid
        if (!license.isValid()) {
            if (license.isExpired()) {
                throw new LicenseException(com.chatbot.shared.exceptions.ErrorCode.LICENSE_EXPIRED, "License has expired");
            } else {
                throw new LicenseException(com.chatbot.shared.exceptions.ErrorCode.LICENSE_INACTIVE, "License is inactive");
            }
        }
        
        return licenseMapper.toResponse(license, user.getEmail());
    }

    @Transactional("appTransactionManager")
    @Caching(evict = {
        @CacheEvict(value = "licenses", key = "#request.userId"),
        @CacheEvict(value = "license-features", allEntries = true),
        @CacheEvict(value = "license-modules", allEntries = true),
        @CacheEvict(value = "license-limits", allEntries = true)
    })
    public LicenseResponse createLicense(CreateLicenseRequest request) {
        log.info("Creating license for user: {} with plan: {}", request.userId(), request.planName());
        
        User user = userService.getUser(request.userId());
        
        // Lock/validate active license before insert to reduce duplicate activation races.
        if (licenseRepository.findActiveLicenseByUserIdWithLock(request.userId()).isPresent()) {
            throw new LicenseException(com.chatbot.shared.exceptions.ErrorCode.CONFLICT, "User already has an active license");
        }
        
        License license = License.builder()
                .userId(user.getId())
                .planName(request.planName())
                .isActive(request.isActive())
                .expiresAt(request.expiresAt())
                .features(request.features())
                .modules(request.modules())
                .limits(request.limits())
                .build();
        
        License savedLicense = licenseRepository.save(license);
        log.info("License created successfully with ID: {}", savedLicense.getId());
        
        return licenseMapper.toResponse(savedLicense, user.getEmail());
    }

    @Transactional("appTransactionManager")
    @Caching(evict = {
        @CacheEvict(value = "licenses", allEntries = true),
        @CacheEvict(value = "license-features", allEntries = true),
        @CacheEvict(value = "license-modules", allEntries = true),
        @CacheEvict(value = "license-limits", allEntries = true)
    })
    public LicenseResponse updateLicense(Long licenseId, UpdateLicenseRequest request) {
        log.info("Updating license: {}", licenseId);
        
        License license = licenseRepository.findById(licenseId)
                .orElseThrow(() -> new LicenseNotFoundException("License not found"));
        
        if (request.planName() != null) {
            license.setPlanName(request.planName());
        }
        
        if (request.isActive() != null) {
            license.setIsActive(request.isActive());
        }
        
        if (request.expiresAt() != null) {
            license.setExpiresAt(request.expiresAt());
        }
        
        if (request.features() != null) {
            license.setFeatures(request.features());
        }
        
        if (request.modules() != null) {
            license.setModules(request.modules());
        }
        
        if (request.limits() != null) {
            license.setLimits(request.limits());
        }
        
        License updatedLicense = licenseRepository.save(license);
        log.info("License updated successfully: {}", licenseId);
        
        User user = userService.getUser(license.getUserId());
        return licenseMapper.toResponse(updatedLicense, user.getEmail());
    }

    @Transactional("appTransactionManager")
    @Caching(evict = {
        @CacheEvict(value = "licenses", allEntries = true),
        @CacheEvict(value = "license-features", allEntries = true),
        @CacheEvict(value = "license-modules", allEntries = true),
        @CacheEvict(value = "license-limits", allEntries = true)
    })
    public void revokeLicense(Long licenseId) {
        log.info("Revoking license: {}", licenseId);
        
        License license = licenseRepository.findById(licenseId)
                .orElseThrow(() -> new LicenseNotFoundException("License not found"));
        
        license.setIsActive(false);
        licenseRepository.save(license);
        
        log.info("License revoked successfully: {}", licenseId);
    }

    @Transactional("appTransactionManager")
    @Caching(evict = {
        @CacheEvict(value = "licenses", key = "#userId"),
        @CacheEvict(value = "license-features", allEntries = true),
        @CacheEvict(value = "license-modules", allEntries = true),
        @CacheEvict(value = "license-limits", allEntries = true)
    })
    public void revokeLicenseForUser(Long userId) {
        log.info("Revoking all licenses for user: {}", userId);
        
        List<License> licenses = licenseRepository.findByUserIdAndIsActive(userId, true);
        
        for (License license : licenses) {
            license.setIsActive(false);
            licenseRepository.save(license);
        }
        
        log.info("Revoked {} licenses for user: {}", licenses.size(), userId);
    }

    @Transactional(value = "appTransactionManager", readOnly = true)
    public boolean hasActiveLicense(Long userId) {
        return licenseRepository.hasActiveLicense(userId);
    }

    @Transactional(value = "appTransactionManager", readOnly = true)
    @Cacheable(value = "license-features", key = "#userId + ':' + #feature")
    public boolean hasFeature(Long userId, String feature) {
        Optional<License> licenseOpt = licenseRepository.findActiveLicenseByUserId(userId);
        return licenseOpt.map(license -> license.hasFeature(feature)).orElse(false);
    }

    @Transactional(value = "appTransactionManager", readOnly = true)
    @Cacheable(value = "license-modules", key = "#userId + ':' + #module")
    public boolean hasModule(Long userId, String module) {
        Optional<License> licenseOpt = licenseRepository.findActiveLicenseByUserId(userId);
        return licenseOpt.map(license -> license.hasModule(module)).orElse(false);
    }

    @Transactional(value = "appTransactionManager", readOnly = true)
    @Cacheable(value = "license-limits", key = "#userId + ':' + #limitKey")
    public Integer getLimit(Long userId, String limitKey) {
        Optional<License> licenseOpt = licenseRepository.findActiveLicenseByUserId(userId);
        return licenseOpt.map(license -> license.getLimit(limitKey)).orElse(null);
    }

    @Transactional(value = "appTransactionManager", readOnly = true)
    public List<License> getExpiredLicenses() {
        return licenseRepository.findExpiredLicenses();
    }

    // --- DEVICE BINDING LOGIC ---

    @Transactional("appTransactionManager")
    @CacheEvict(value = "device-bindings", key = "#userId")
    public DeviceBindingResponse bindDevice(Long userId, String deviceId, String deviceName) {
        if (deviceId == null || deviceId.isBlank() || deviceId.length() > 128) {
            throw new LicenseException(
                    com.chatbot.shared.exceptions.ErrorCode.BAD_REQUEST,
                    "Invalid device ID");
        }
        log.info("Binding device {} for user {}", deviceId, userId);
        
        Optional<DeviceBinding> existingBindingOpt =
                deviceBindingRepository.findByUserIdAndDeviceIdWithLock(userId, deviceId);
        
        if (existingBindingOpt.isPresent()) {
            DeviceBinding binding = existingBindingOpt.get();
            binding.setStatus("ACTIVE");
            binding.setLastSeenAt(DateUtils.nowUtc());
            if (deviceName != null && !deviceName.isBlank()) {
                binding.setDeviceName(deviceName);
            }
            DeviceBinding saved = deviceBindingRepository.save(binding);
            log.info("Updated existing device binding ID: {} for device {}", saved.getId(), deviceId);
            return licenseMapper.toResponse(saved);
        }
        
        long activeDeviceCount = deviceBindingRepository.countByUserIdAndStatus(userId, "ACTIVE");
        if (activeDeviceCount >= MAX_DEVICES_PER_USER) {
            throw new LicenseException(
                com.chatbot.shared.exceptions.ErrorCode.LIMIT_EXCEEDED,
                "Quá giới hạn số lượng thiết bị kích hoạt (tối đa " + MAX_DEVICES_PER_USER + " thiết bị). Vui lòng hủy liên kết thiết bị cũ trước khi kích hoạt thiết bị mới."
            );
        }
        
        DeviceBinding newBinding = DeviceBinding.builder()
                .userId(userId)
                .deviceId(deviceId)
                .deviceName(deviceName != null && !deviceName.isBlank() ? deviceName : "Local Client (" + deviceId + ")")
                .status("ACTIVE")
                .activatedAt(DateUtils.nowUtc())
                .lastSeenAt(DateUtils.nowUtc())
                .build();
        
        DeviceBinding saved = deviceBindingRepository.save(newBinding);
        log.info("Bound new device ID: {} for user {}", saved.getId(), userId);
        return licenseMapper.toResponse(saved);
    }

    @Transactional(value = "appTransactionManager", readOnly = true)
    @Cacheable(value = "device-bindings", key = "#userId")
    public List<DeviceBindingResponse> getUserDevices(Long userId) {
        log.debug("Fetching device bindings for user: {}", userId);
        return deviceBindingRepository.findByUserIdAndStatus(userId, "ACTIVE")
                .stream()
                .map(licenseMapper::toResponse)
                .collect(Collectors.toList());
    }

    @Transactional("appTransactionManager")
    @CacheEvict(value = "device-bindings", key = "#userId")
    public void unbindDevice(Long userId, String deviceId) {
        log.info("Unbinding device {} for user {}", deviceId, userId);
        
        Optional<DeviceBinding> bindingOpt = deviceBindingRepository.findByUserIdAndDeviceId(userId, deviceId);
        if (bindingOpt.isEmpty()) {
            throw new LicenseNotFoundException("Thiết bị không tồn tại hoặc không thuộc tài khoản của bạn.");
        }
        
        DeviceBinding binding = bindingOpt.get();
        binding.setStatus("REVOKED");
        deviceBindingRepository.save(binding);
        log.info("Unbound device {} for user {}", deviceId, userId);
    }
}
