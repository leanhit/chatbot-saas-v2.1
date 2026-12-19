package com.chatbot.shared.location.service;

import com.chatbot.shared.location.dto.ProvinceResponse;
import com.chatbot.shared.location.dto.DistrictResponse;
import com.chatbot.shared.location.dto.WardResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.core.type.TypeReference;
import org.springframework.stereotype.Service;

import javax.annotation.PostConstruct;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class LocationService {

    private List<ProvinceResponse> provinces;
    private List<DistrictResponse> districts;
    private List<WardResponse> wards;
    private Map<String, List<DistrictResponse>> districtsByProvince;
    private Map<String, List<WardResponse>> wardsByDistrict;

    @PostConstruct
    public void initData() {
        try {
            ObjectMapper mapper = new ObjectMapper();
            mapper.registerModule(new com.fasterxml.jackson.datatype.jsr310.JavaTimeModule());
            mapper.configure(com.fasterxml.jackson.databind.SerializationFeature.WRITE_DATES_AS_TIMESTAMPS, false);
            
            // Load provinces
            InputStream provincesStream = getClass().getClassLoader()
                .getResourceAsStream("data/provinces.json");
            provinces = mapper.readValue(provincesStream, new TypeReference<List<ProvinceResponse>>() {});
            
            // Load districts
            InputStream districtsStream = getClass().getClassLoader()
                .getResourceAsStream("data/districts.json");
            districts = mapper.readValue(districtsStream, new TypeReference<List<DistrictResponse>>() {});
            
            // Load wards
            InputStream wardsStream = getClass().getClassLoader()
                .getResourceAsStream("data/wards.json");
            wards = mapper.readValue(wardsStream, new TypeReference<List<WardResponse>>() {});
            
            // Create lookup maps
            districtsByProvince = districts.stream()
                .collect(Collectors.groupingBy(DistrictResponse::provinceCode));
            
            wardsByDistrict = wards.stream()
                .collect(Collectors.groupingBy(WardResponse::districtCode));
                
        } catch (Exception e) {
            throw new RuntimeException("Failed to load location data", e);
        }
    }

    public List<ProvinceResponse> getAllProvinces() {
        return provinces;
    }

    public List<DistrictResponse> getDistrictsByProvinceCode(String provinceCode) {
        return districtsByProvince.getOrDefault(provinceCode, new ArrayList<>());
    }

    public List<WardResponse> getWardsByDistrictCode(String districtCode) {
        return wardsByDistrict.getOrDefault(districtCode, new ArrayList<>());
    }
}
