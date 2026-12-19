package com.chatbot.core.identity.controller;

import com.chatbot.core.identity.dto.TwoFactorCodeRequest;
import com.chatbot.core.identity.security.CustomUserDetails;
import com.chatbot.core.identity.service.TwoFactorService;
import com.chatbot.shared.dto.ApiResponse;
import com.chatbot.config.JacksonConfig;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class TwoFactorControllerRequestTest {

    @Test
    void enableAndDisablePreserveCodeAndResponseContracts() throws Exception {
        TwoFactorService service = mock(TwoFactorService.class);
        when(service.enable("user@example.test", "123456")).thenReturn(true);
        when(service.disable("user@example.test", "654321")).thenReturn(true);
        TwoFactorController controller = new TwoFactorController(service);
        CustomUserDetails user = mockUser();
        ObjectMapper mapper = new JacksonConfig().objectMapper();
        TwoFactorCodeRequest enableRequest = mapper.readValue(
                "{\"code\":\"123456\"}", TwoFactorCodeRequest.class);
        TwoFactorCodeRequest disableRequest = mapper.readValue(
                "{\"code\":\"654321\"}", TwoFactorCodeRequest.class);

        ResponseEntity<ApiResponse<Map<String, Object>>> enabled =
                controller.enable(user, enableRequest);
        ResponseEntity<ApiResponse<Map<String, Object>>> disabled =
                controller.disable(user, disableRequest);

        assertEquals(HttpStatus.OK, enabled.getStatusCode());
        assertEquals(Boolean.TRUE, enabled.getBody().getData().get("enabled"));
        assertEquals(HttpStatus.OK, disabled.getStatusCode());
        assertEquals(Boolean.FALSE, disabled.getBody().getData().get("enabled"));
        verify(service).enable("user@example.test", "123456");
        verify(service).disable("user@example.test", "654321");
    }

    @Test
    void blankCodePreservesApiErrorWithoutCallingService() {
        TwoFactorService service = mock(TwoFactorService.class);
        TwoFactorController controller = new TwoFactorController(service);
        CustomUserDetails user = mockUser();

        ResponseEntity<ApiResponse<Map<String, Object>>> enabled =
                controller.enable(user, new TwoFactorCodeRequest(" "));
        ResponseEntity<ApiResponse<Map<String, Object>>> disabled =
                controller.disable(user, new TwoFactorCodeRequest(null));

        assertEquals(HttpStatus.BAD_REQUEST, enabled.getStatusCode());
        assertFalse(enabled.getBody().isSuccess());
        assertEquals("code is required", enabled.getBody().getMessage());
        assertEquals(HttpStatus.BAD_REQUEST, disabled.getStatusCode());
        assertFalse(disabled.getBody().isSuccess());
        assertEquals("code is required", disabled.getBody().getMessage());
        verifyNoInteractions(service);
    }

    private CustomUserDetails mockUser() {
        CustomUserDetails user = mock(CustomUserDetails.class);
        when(user.getUsername()).thenReturn("user@example.test");
        return user;
    }
}
