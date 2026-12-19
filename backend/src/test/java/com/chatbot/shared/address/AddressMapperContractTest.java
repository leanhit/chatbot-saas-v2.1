package com.chatbot.shared.address;

import com.chatbot.shared.address.dto.AddressDetailResponse;
import com.chatbot.shared.address.dto.AddressRequest;
import com.chatbot.shared.address.dto.AddressResponse;
import com.chatbot.shared.address.mapper.AddressMapper;
import com.chatbot.shared.address.model.Address;
import com.chatbot.shared.address.model.OwnerType;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class AddressMapperContractTest {

    private final AddressMapper mapper = new AddressMapper();

    @Test
    void mapsRequestToEntityAndDefaultsCountry() {
        AddressRequest request = AddressRequest.builder()
                .ownerType(OwnerType.USER)
                .ownerId(10L)
                .houseNumber("12")
                .street("Main")
                .ward("Ward 1")
                .district("District 1")
                .province("HCM")
                .build();

        Address address = mapper.toEntity(7L, request);

        assertEquals(7L, address.getTenantId());
        assertEquals(OwnerType.USER, address.getOwnerType());
        assertEquals(10L, address.getOwnerId());
        assertEquals("12", address.getHouseNumber());
        assertEquals("Main", address.getStreet());
        assertEquals("Vietnam", address.getCountry());
    }

    @Test
    void mapsDetailAndLegacyFullAddressWithoutDuplicatingCountry() {
        Address address = Address.builder()
                .id(20L)
                .tenantId(7L)
                .ownerType(OwnerType.TENANT)
                .ownerId(7L)
                .houseNumber("12")
                .street("Main")
                .ward("Ward 1")
                .district("District 1")
                .province("HCM")
                .country("Vietnam")
                .build();

        AddressDetailResponse detail = mapper.toDetailDto(address);
        AddressResponse summary = mapper.toResponseDto(address);

        assertEquals(20L, detail.id());
        assertEquals(OwnerType.TENANT, detail.ownerType());
        assertEquals(7L, detail.ownerId());
        assertEquals("12", detail.houseNumber());
        assertEquals("Vietnam", detail.country());
        assertEquals("12 Main, Ward 1, District 1, HCM", detail.fullAddress());
        assertEquals(detail.fullAddress(), summary.fullAddress());
        assertNull(mapper.toDetailDto(null));
        assertNull(mapper.toResponseDto(null));
    }

    @Test
    void buildsFullAddressWithAvailablePartsOnly() {
        Address address = Address.builder()
                .houseNumber(null)
                .street(null)
                .ward("Ward")
                .district(null)
                .province("Province")
                .build();

        AddressDetailResponse detail = mapper.toDetailDto(address);

        assertEquals("Ward, Province", detail.fullAddress());
    }
}
