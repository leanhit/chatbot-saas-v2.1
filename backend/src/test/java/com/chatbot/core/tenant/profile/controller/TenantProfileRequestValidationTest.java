package com.chatbot.core.tenant.profile.controller;

import com.chatbot.core.tenant.profile.dto.TenantProfileRequest;
import com.chatbot.core.tenant.profile.service.TenantProfileService;
import com.chatbot.core.tenant.repository.TenantRepository;
import com.chatbot.core.tenant.service.TenantPermissionValidator;
import com.chatbot.core.tenant.security.TenantAccessGuard;
import com.chatbot.shared.storage.UploadSafetyValidator;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class TenantProfileRequestValidationTest {

    @Test
    void partialProfileFieldsStayOptionalAndOversizedColorIsRejected() throws Exception {
        TenantProfileService service = mock(TenantProfileService.class);
        TenantRepository tenantRepository = mock(TenantRepository.class);
        TenantPermissionValidator permissionValidator = mock(TenantPermissionValidator.class);
        TenantAccessGuard tenantAccessGuard = mock(TenantAccessGuard.class);
        TenantProfileController controller = new TenantProfileController(
                service, tenantRepository, permissionValidator, tenantAccessGuard,
                new UploadSafetyValidator());
        LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean();
        validator.afterPropertiesSet();
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setValidator(validator)
                .build();

        try {
            assertTrue(validator.getValidator().validate(TenantProfileRequest.builder().build()).isEmpty());
            assertTrue(validator.getValidator().validate(
                    TenantProfileRequest.builder().primaryColor("x".repeat(50)).build()).isEmpty());

            String body = "{\"primaryColor\":\"" + "x".repeat(51) + "\"}";
            mockMvc.perform(put("/api/tenant/acme/profile")
                            .contentType("application/json")
                            .content(body))
                    .andExpect(status().isBadRequest());
            mockMvc.perform(put("/api/tenant/acme")
                            .contentType("application/json")
                            .content(body))
                    .andExpect(status().isBadRequest());
            mockMvc.perform(multipart("/api/tenant/acme")
                            .file(new MockMultipartFile(
                                    "request", "request.json", "application/json", body.getBytes()))
                            .with(request -> {
                                request.setMethod("PUT");
                                return request;
                            }))
                    .andExpect(status().isBadRequest());
            verifyNoInteractions(service, tenantRepository, permissionValidator);
        } finally {
            validator.close();
        }
    }
}
