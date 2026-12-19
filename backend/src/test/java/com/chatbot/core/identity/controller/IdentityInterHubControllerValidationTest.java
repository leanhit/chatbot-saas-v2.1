package com.chatbot.core.identity.controller;

import com.chatbot.core.identity.service.TenantGrpcService;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class IdentityInterHubControllerValidationTest {

    @Test
    void tenantKeyEndpointsRejectBlankKeyBeforeCallingService() throws Exception {
        TenantGrpcService tenantGrpcService = mock(TenantGrpcService.class);
        LocalValidatorFactoryBean validator = createValidator();

        try {
            MockMvc mockMvc = createMockMvc(tenantGrpcService, validator);
            mockMvc.perform(post("/api/identity-inter-hub/identity/validate-tenant")
                            .contentType("application/json")
                            .content("{\"tenantKey\":\" \"}"))
                    .andExpect(status().isBadRequest());
            mockMvc.perform(post("/api/identity-inter-hub/identity/check-tenant")
                            .contentType("application/json")
                            .content("{}"))
                    .andExpect(status().isBadRequest());

            verifyNoInteractions(tenantGrpcService);
        } finally {
            validator.close();
        }
    }

    @Test
    void tenantKeyEndpointsKeepRequestAndResponseContract() throws Exception {
        TenantGrpcService tenantGrpcService = mock(TenantGrpcService.class);
        when(tenantGrpcService.validateTenant("acme")).thenReturn(true);
        when(tenantGrpcService.checkTenantExists("acme")).thenReturn(true);
        LocalValidatorFactoryBean validator = createValidator();

        try {
            MockMvc mockMvc = createMockMvc(tenantGrpcService, validator);
            mockMvc.perform(post("/api/identity-inter-hub/identity/validate-tenant")
                            .contentType("application/json")
                            .content("{\"tenantKey\":\"acme\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true))
                    .andExpect(jsonPath("$.data.valid").value(true))
                    .andExpect(jsonPath("$.data.tenantKey").value("acme"));
            mockMvc.perform(post("/api/identity-inter-hub/identity/check-tenant")
                            .contentType("application/json")
                            .content("{\"tenantKey\":\"acme\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true))
                    .andExpect(jsonPath("$.data.exists").value(true))
                    .andExpect(jsonPath("$.data.tenantKey").value("acme"));

            verify(tenantGrpcService).validateTenant("acme");
            verify(tenantGrpcService).checkTenantExists("acme");
        } finally {
            validator.close();
        }
    }

    private LocalValidatorFactoryBean createValidator() {
        LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean();
        validator.afterPropertiesSet();
        return validator;
    }

    private MockMvc createMockMvc(
            TenantGrpcService tenantGrpcService,
            LocalValidatorFactoryBean validator) {
        return MockMvcBuilders.standaloneSetup(new IdentityInterHubController(tenantGrpcService))
                .setValidator(validator)
                .build();
    }
}
