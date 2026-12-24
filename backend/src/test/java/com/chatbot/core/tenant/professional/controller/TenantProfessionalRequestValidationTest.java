package com.chatbot.core.tenant.professional.controller;

import com.chatbot.core.tenant.professional.dto.TenantProfessionalRequest;
import com.chatbot.core.tenant.professional.service.TenantProfessionalService;
import com.chatbot.core.tenant.repository.TenantRepository;
import com.chatbot.core.tenant.service.TenantPermissionValidator;
import com.chatbot.core.tenant.security.TenantAccessGuard;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class TenantProfessionalRequestValidationTest {

    @Test
    void optionalFieldsStayOptionalAndOversizedCompanyIsRejectedBeforeService() throws Exception {
        TenantProfessionalService service = mock(TenantProfessionalService.class);
        TenantRepository tenantRepository = mock(TenantRepository.class);
        TenantPermissionValidator permissionValidator = mock(TenantPermissionValidator.class);
        TenantAccessGuard tenantAccessGuard = mock(TenantAccessGuard.class);
        TenantProfessionalController controller = new TenantProfessionalController(
                service, tenantRepository, permissionValidator, tenantAccessGuard);
        LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean();
        validator.afterPropertiesSet();
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setValidator(validator)
                .build();

        try {
            assertTrue(validator.getValidator().validate(
                    TenantProfessionalRequest.builder().build()).isEmpty());
            assertTrue(validator.getValidator().validate(
                    TenantProfessionalRequest.builder().company("x".repeat(200)).build()).isEmpty());

            mockMvc.perform(put("/api/v1/tenant/professional/acme")
                            .contentType("application/json")
                            .content("{\"company\":\"" + "x".repeat(201) + "\"}"))
                    .andExpect(status().isBadRequest());
            verifyNoInteractions(service, tenantRepository, permissionValidator);
        } finally {
            validator.close();
        }
    }
}
