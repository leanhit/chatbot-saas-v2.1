package com.chatbot.shared.address.mapper;

import org.springframework.stereotype.Component;

import com.chatbot.shared.address.dto.*;
import com.chatbot.shared.address.model.Address;

@Component
public class AddressMapper {

    public Address toEntity(Long tenantId, AddressRequest dto) {
        return Address.builder()
                .tenantId(tenantId)
                .ownerType(dto.ownerType())
                .ownerId(dto.ownerId())
                .houseNumber(dto.houseNumber())
                .street(dto.street())
                .ward(dto.ward())
                .district(dto.district())
                .province(dto.province())
                .country(dto.country() != null ? dto.country() : "Vietnam")
                .build();
    }

    public AddressResponse toResponseDto(Address entity) {
        if (entity == null) return null;
        return AddressResponse.builder()
                .id(entity.getId())
                .fullAddress(buildFullAddress(entity))
                .build();
    }

    public AddressDetailResponse toDetailDto(Address entity) {
        if (entity == null) return null;
        return AddressDetailResponse.builder()
                .id(entity.getId())
                .ownerType(entity.getOwnerType())
                .ownerId(entity.getOwnerId())
                .houseNumber(entity.getHouseNumber())
                .street(entity.getStreet())
                .ward(entity.getWard())
                .district(entity.getDistrict())
                .province(entity.getProvince())
                .country(entity.getCountry())
                .fullAddress(buildFullAddress(entity))
                .build();
    }

    private String buildFullAddress(Address e) {
        // Sử dụng StringJoiner để tự động xử lý dấu phẩy giữa các thành phần
        java.util.StringJoiner joiner = new java.util.StringJoiner(", ");
        
        String houseAndStreet = (e.getHouseNumber() != null ? e.getHouseNumber() : "") + 
                                " " + 
                                (e.getStreet() != null ? e.getStreet() : "");
        
        if (!houseAndStreet.trim().isEmpty()) joiner.add(houseAndStreet.trim());
        if (e.getWard() != null && !e.getWard().isEmpty()) joiner.add(e.getWard());
        if (e.getDistrict() != null && !e.getDistrict().isEmpty()) joiner.add(e.getDistrict());
        if (e.getProvince() != null && !e.getProvince().isEmpty()) joiner.add(e.getProvince());
        
        return joiner.toString();
    }
    

}
