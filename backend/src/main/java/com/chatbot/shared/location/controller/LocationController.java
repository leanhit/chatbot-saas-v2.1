package com.chatbot.shared.location.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import com.chatbot.shared.location.dto.ProvinceResponse;
import com.chatbot.shared.location.dto.DistrictResponse;
import com.chatbot.shared.location.dto.WardResponse;
import com.chatbot.shared.location.service.LocationService;

import java.util.List;

@RestController
@RequestMapping("/api/locations")
@RequiredArgsConstructor
@Tag(name = "Location Management", description = "Vietnam provinces, districts, and wards management")
public class LocationController {

    private final LocationService locationService;

    @GetMapping("/provinces")
    @Operation(
        summary = "Get all provinces",
        description = "Retrieve list of all Vietnamese provinces",
        responses = {
            @ApiResponse(responseCode = "200", description = "Provinces retrieved successfully"),
            @ApiResponse(responseCode = "500", description = "Internal server error")
        }
    )
    public ResponseEntity<com.chatbot.shared.dto.ApiResponse<List<ProvinceResponse>>> getProvinces() {
        return ResponseEntity.ok(com.chatbot.shared.dto.ApiResponse.success(locationService.getAllProvinces()));
    }

    @GetMapping("/districts")
    @Operation(
        summary = "Get districts by province code",
        description = "Retrieve list of districts for a specific province",
        responses = {
            @ApiResponse(responseCode = "200", description = "Districts retrieved successfully"),
            @ApiResponse(responseCode = "400", description = "Invalid province code"),
            @ApiResponse(responseCode = "404", description = "Province not found"),
            @ApiResponse(responseCode = "500", description = "Internal server error")
        }
    )
    public ResponseEntity<com.chatbot.shared.dto.ApiResponse<List<DistrictResponse>>> getDistricts(
            @RequestParam String provinceCode) {
        
        List<DistrictResponse> districts = locationService.getDistrictsByProvinceCode(provinceCode);
        return ResponseEntity.ok(com.chatbot.shared.dto.ApiResponse.success(districts));
    }

    @GetMapping("/wards")
    @Operation(
        summary = "Get wards by district code",
        description = "Retrieve list of wards for a specific district",
        responses = {
            @ApiResponse(responseCode = "200", description = "Wards retrieved successfully"),
            @ApiResponse(responseCode = "400", description = "Invalid district code"),
            @ApiResponse(responseCode = "404", description = "District not found"),
            @ApiResponse(responseCode = "500", description = "Internal server error")
        }
    )
    public ResponseEntity<com.chatbot.shared.dto.ApiResponse<List<WardResponse>>> getWards(
            @RequestParam String districtCode) {
        
        List<WardResponse> wards = locationService.getWardsByDistrictCode(districtCode);
        return ResponseEntity.ok(com.chatbot.shared.dto.ApiResponse.success(wards));
    }
}
