package com.chatbot.shared.location;

import com.chatbot.shared.location.dto.DistrictResponse;
import com.chatbot.shared.location.dto.ProvinceResponse;
import com.chatbot.shared.location.dto.WardResponse;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class LocationResponseContractTest {

    @Test
    void preservesProvinceDistrictWardFields() {
        ProvinceResponse province = new ProvinceResponse(
                "01", "Ha Noi", "Ha Noi", "Thanh pho Ha Noi",
                "Ha Noi City", "ha-noi", "Thanh pho Trung uong", "01", "Dong Bang Song Hong", "DBSH"
        );
        DistrictResponse district = new DistrictResponse(
                "001", "Ba Dinh", "Ba Dinh", "Quan Ba Dinh",
                "Ba Dinh District", "ba-dinh", "01", "Quan", "quan"
        );
        WardResponse ward = new WardResponse(
                "00001", "Phuc Xa", "Phuc Xa", "Phuong Phuc Xa",
                "Phuc Xa Ward", "phuc-xa", "001", "Phuong", "phuong"
        );

        assertEquals("01", province.code());
        assertEquals("Thanh pho Ha Noi", province.fullName());
        assertEquals("001", district.code());
        assertEquals("01", district.provinceCode());
        assertEquals("00001", ward.code());
        assertEquals("001", ward.districtCode());

        assertNull(new DistrictResponse(null, null, null, null, null, null, null, null, null).provinceCode());
    }
}
