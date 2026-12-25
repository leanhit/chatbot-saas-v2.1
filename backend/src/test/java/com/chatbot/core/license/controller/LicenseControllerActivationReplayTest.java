package com.chatbot.core.license.controller;

import com.chatbot.core.identity.service.JwtService;
import com.chatbot.core.license.dto.LicenseResponse;
import com.chatbot.core.license.service.LicenseService;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class LicenseControllerActivationReplayTest {

    @Test
    void rejectsReplayedActivationTokenWithConflict() {
        LicenseService licenseService = mock(LicenseService.class);
        JwtService jwtService = mock(JwtService.class);
        when(jwtService.verifyLicenseSignedByCloud("tok")).thenReturn(true);
        when(jwtService.isLicenseExpired("tok")).thenReturn(false);
        when(jwtService.isTokenBlacklisted("tok")).thenReturn(true);

        LicenseController controller = new LicenseController(licenseService, jwtService);
        ResponseEntity<?> response = controller.activationCallback("tok", null);

        assertEquals(HttpStatus.CONFLICT, response.getStatusCode());
        verifyNoInteractions(licenseService);
    }

    @Test
    void consumesActivationTokenAndHandlesNullRedirectUrl() {
        LicenseService licenseService = mock(LicenseService.class);
        JwtService jwtService = mock(JwtService.class);
        when(jwtService.verifyLicenseSignedByCloud("tok")).thenReturn(true);
        when(jwtService.isLicenseExpired("tok")).thenReturn(false);
        when(jwtService.isTokenBlacklisted("tok")).thenReturn(false);
        when(jwtService.extractEmailFromLicense("tok")).thenReturn("u@test.com");
        when(jwtService.extractUserId("tok")).thenReturn("5");
        when(jwtService.extractExpiration("tok")).thenReturn(null);
        when(jwtService.extractFeatures("tok")).thenReturn(List.of());
        when(jwtService.extractModules("tok")).thenReturn(List.of());
        when(jwtService.extractLimits("tok")).thenReturn(Map.of());
        when(licenseService.hasActiveLicense(5L)).thenReturn(false);
        when(licenseService.createLicense(any())).thenReturn(mock(LicenseResponse.class));

        LicenseController controller = new LicenseController(licenseService, jwtService);
        ResponseEntity<?> response = controller.activationCallback("tok", null);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        verify(jwtService).revokeToken("tok");
    }
}
