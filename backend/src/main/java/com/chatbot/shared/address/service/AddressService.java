package com.chatbot.shared.address.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.chatbot.shared.address.dto.*;
import com.chatbot.shared.address.mapper.AddressMapper;
import com.chatbot.shared.address.model.Address;
import com.chatbot.shared.address.model.OwnerType;
import com.chatbot.shared.address.repository.AddressRepository;
import com.chatbot.core.tenant.model.Tenant;
import com.chatbot.core.tenant.repository.TenantRepository;

import java.util.Optional;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
@Transactional("sharedTransactionManager")
public class AddressService {

    private final AddressRepository addressRepository;
    private final AddressMapper addressMapper;
    private final TenantRepository tenantRepository;

    @Transactional("sharedTransactionManager")
    public AddressResponse createAddress(Long tenantId, AddressRequest dto) {
        // Kiểm tra xem owner đã có địa chỉ chưa
        Optional<Address> existingAddress = addressRepository.findByTenantIdAndOwnerTypeAndOwnerId(tenantId, dto.ownerType(), dto.ownerId());
        if (existingAddress.isPresent()) {
            throw new RuntimeException("Owner already has an address. Use update instead.");
        }
        
        Address address = addressMapper.toEntity(tenantId, dto);
        return addressMapper.toResponseDto(addressRepository.save(address));
    }

    // Lấy địa chỉ duy nhất của owner, nếu chưa có thì tạo mới
    @Transactional("sharedTransactionManager")
    public AddressDetailResponse getOrCreateSingleAddress(Long tenantId, OwnerType type, Long ownerId) {
        Optional<Address> existingAddress = addressRepository.findByTenantIdAndOwnerTypeAndOwnerId(tenantId, type, ownerId);
        
        if (existingAddress.isPresent()) {
            return addressMapper.toDetailDto(existingAddress.get());
        } else {
            // Tạo địa chỉ trống mặc định
            AddressRequest emptyAddress = AddressRequest.builder()
                .ownerType(type)
                .ownerId(ownerId)
                .houseNumber("")
                .street("")
                .ward("")
                .district("")
                .province("")
                .country("Vietnam")
                    .build();
            Address newAddress = addressMapper.toEntity(tenantId, emptyAddress);
            return addressMapper.toDetailDto(addressRepository.save(newAddress));
        }
    }

    // Lấy địa chỉ duy nhất của user (không cần tenant)
    public AddressDetailResponse getUserAddress(OwnerType type, Long ownerId) {
        Optional<Address> address = addressRepository.findByOwnerTypeAndOwnerId(type, ownerId);
        return address.map(addressMapper::toDetailDto)
                .orElseThrow(() -> new RuntimeException("Address not found for user"));
    }

    // Lấy hoặc tạo địa chỉ duy nhất cho user (không cần tenant)
    @Transactional("sharedTransactionManager")
    public AddressDetailResponse getOrCreateUserAddress(OwnerType type, Long ownerId) {
        Optional<Address> existingAddress = addressRepository.findByOwnerTypeAndOwnerId(type, ownerId);
        
        if (existingAddress.isPresent()) {
            return addressMapper.toDetailDto(existingAddress.get());
        } else {
            // Tạo địa chỉ trống mặc định
            AddressRequest emptyAddress = AddressRequest.builder()
                .ownerType(type)
                .ownerId(ownerId)
                .houseNumber("")
                .street("")
                .ward("")
                .district("")
                .province("")
                .country("Vietnam")
                    .build();
            Address newAddress = addressMapper.toEntity(null, emptyAddress); // tenantId = null
            return addressMapper.toDetailDto(addressRepository.save(newAddress));
        }
    }

    // Lấy địa chỉ duy nhất của owner (nếu có)
    public AddressDetailResponse getSingleAddressByOwner(Long tenantId, OwnerType type, Long ownerId) {
        Optional<Address> address = addressRepository.findByTenantIdAndOwnerTypeAndOwnerId(tenantId, type, ownerId);
        return address.map(addressMapper::toDetailDto)
                .orElseThrow(() -> new RuntimeException("Address not found for owner"));
    }

    public Map<Long, AddressDetailResponse> getAddressesByTenantIds(List<Long> tenantIds) {
        if (tenantIds == null || tenantIds.isEmpty()) {
            return Map.of();
        }
        return addressRepository.findByTenantIdInAndOwnerType(tenantIds, OwnerType.TENANT)
                .stream()
                .collect(Collectors.toMap(
                        Address::getTenantId,
                        addressMapper::toDetailDto,
                        (existing, replacement) -> existing));
    }

    public AddressDetailResponse getAddressDetail(Long tenantId, Long id) {
        Address address = addressRepository.findByIdAndTenantId(id, tenantId)
                .orElseThrow(() -> new RuntimeException("Address not found"));
        return addressMapper.toDetailDto(address);
    }

    // Helper method to update address fields from DTO
    private void updateAddressFields(Address address, AddressUpdateRequest dto) {
        if (dto.street() != null) {
            address.setStreet(dto.street());
        }
        if (dto.houseNumber() != null) {
            address.setHouseNumber(dto.houseNumber());
        }
        if (dto.ward() != null) {
            address.setWard(dto.ward());
        }
        if (dto.district() != null) {
            address.setDistrict(dto.district());
        }
        if (dto.province() != null) {
            address.setProvince(dto.province());
        }
        if (dto.country() != null) {
            address.setCountry(dto.country());
        } else {
            // Nếu country null, giữ nguyên giá trị cũ hoặc set default
            if (address.getCountry() == null) {
                address.setCountry("Vietnam");
            }
        }
    }

    @Transactional("sharedTransactionManager")
    public AddressDetailResponse updateUserAddress(OwnerType type, Long ownerId, AddressUpdateRequest dto) {
        Address address = addressRepository.findByOwnerTypeAndOwnerId(type, ownerId)
                .orElseThrow(() -> new RuntimeException("Address not found for user"));

        updateAddressFields(address, dto);
        return addressMapper.toDetailDto(addressRepository.save(address));
    }

    @Transactional("sharedTransactionManager")
    public AddressDetailResponse updateTenantAddress(String tenantKey, AddressUpdateRequest dto) {
        // Find tenant by tenantKey to get tenantId
        Tenant tenant = tenantRepository.findByTenantKey(tenantKey)
                .orElseThrow(() -> new RuntimeException("Tenant not found with key: " + tenantKey));
        
        Address address = addressRepository.findByTenantIdAndOwnerTypeAndOwnerId(
            tenant.getId(), OwnerType.TENANT, tenant.getId())
                .orElseThrow(() -> new RuntimeException("Tenant address not found"));

        updateAddressFields(address, dto);
        return addressMapper.toDetailDto(addressRepository.save(address));
    }

    @Transactional("sharedTransactionManager")
    public AddressResponse updateAddressField(Long tenantId, Long id, String field, String value) {
        Address address = addressRepository.findByIdAndTenantId(id, tenantId)
                .orElseThrow(() -> new RuntimeException("Address not found"));

        switch (field) {
            case "houseNumber":
                address.setHouseNumber(value);
                break;
            case "street":
                address.setStreet(value);
                break;
            case "ward":
                address.setWard(value);
                break;
            case "district":
                address.setDistrict(value);
                break;
            case "province":
                address.setProvince(value);
                break;
            case "country":
                address.setCountry(value != null ? value : "Vietnam");
                break;
            default:
                throw new RuntimeException("Invalid field: " + field);
        }

        return addressMapper.toResponseDto(addressRepository.save(address));
    }

    @Transactional("sharedTransactionManager")
    public AddressDetailResponse updateAddressFields(Long tenantId, Long id, AddressUpdateRequest dto) {
        Address address = addressRepository.findByIdAndTenantId(id, tenantId)
                .orElseThrow(() -> new RuntimeException("Address not found"));

        updateAddressFields(address, dto);
        return addressMapper.toDetailDto(addressRepository.save(address));
    }

    // Helper method to update address fields from AddressRequest
    private void updateAddressFields(Address address, AddressRequest dto) {
        if (dto.houseNumber() != null) {
            address.setHouseNumber(dto.houseNumber());
        }
        if (dto.street() != null) {
            address.setStreet(dto.street());
        }
        if (dto.ward() != null) {
            address.setWard(dto.ward());
        }
        if (dto.district() != null) {
            address.setDistrict(dto.district());
        }
        if (dto.province() != null) {
            address.setProvince(dto.province());
        }
        if (dto.country() != null) {
            address.setCountry(dto.country());
        } else {
            // Nếu country null, giữ nguyên giá trị cũ hoặc set default
            if (address.getCountry() == null) {
                address.setCountry("Vietnam");
            }
        }
    }

    @Transactional("sharedTransactionManager")
    public AddressResponse updateAddress(Long tenantId, Long id, AddressRequest dto) {
        try {
            log.info("🔄 [ADDRESS UPDATE] Starting address update - tenantId: {}, addressId: {}", tenantId, id);
            log.info("📋 [ADDRESS UPDATE] Request data: houseNumber={}, street={}, ward={}, district={}, province={}, country={}", 
                    dto.houseNumber(), dto.street(), dto.ward(), dto.district(), dto.province(), dto.country());
            log.info("👤 [ADDRESS UPDATE] Owner info - type: {}, ownerId: {}", dto.ownerType(), dto.ownerId());
            
            Address address = addressRepository.findByIdAndTenantId(id, tenantId)
                    .orElseThrow(() -> {
                        log.error("❌ [ADDRESS UPDATE] Address not found - id: {}, tenantId: {}", id, tenantId);
                        return new RuntimeException("Address not found");
                    });

            log.info("✅ [ADDRESS UPDATE] Found existing address: {}", address.getId());
            updateAddressFields(address, dto);
            
            Address saved = addressRepository.save(address);
            log.info("✅ [ADDRESS UPDATE] Address updated successfully: {}", saved.getId());
            
            return addressMapper.toResponseDto(saved);
            
        } catch (RuntimeException e) {
            log.error("❌ [ADDRESS UPDATE] Runtime error: {}", e.getMessage(), e);
            throw e;
        } catch (Exception e) {
            log.error("💥 [ADDRESS UPDATE] Unexpected error: {}", e.getMessage(), e);
            throw new RuntimeException("Failed to update address: " + e.getMessage(), e);
        }
    }

    @Transactional("sharedTransactionManager")
    public void deleteAddress(Long tenantId, Long id) {
        Address address = addressRepository.findByIdAndTenantId(id, tenantId)
                .orElseThrow(() -> new RuntimeException("Address not found"));
        addressRepository.delete(address);
    }

    @Transactional("sharedTransactionManager")
    public void createEmptyAddressForUser(Long userId) {
        AddressRequest emptyAddress = AddressRequest.builder()
            .ownerType(OwnerType.USER)
            .ownerId(userId)
            .houseNumber("")
            .street("")
            .ward("")
            .district("")
            .province("")
            .country("Vietnam")
                .build();
        try {
            Address address = addressMapper.toEntity(null, emptyAddress); // tenantId = null cho user address
            addressRepository.save(address);
            log.info("Đã tạo địa chỉ trống mặc định cho user ID: {}", userId);
        } catch (Exception e) {
            log.error("Lỗi khi tạo địa chỉ mặc định cho user {}: {}", userId, e.getMessage());
        }
    }

    }