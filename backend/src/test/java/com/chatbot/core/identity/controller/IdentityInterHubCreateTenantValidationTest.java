package com.chatbot.core.identity.controller;

import com.chatbot.config.JacksonConfig;
import com.chatbot.core.identity.service.TenantGrpcService;
import com.chatbot.core.tenant.grpc.TenantServiceProto.TenantResponse;
import org.junit.jupiter.api.Test;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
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

class IdentityInterHubCreateTenantValidationTest {

    @Test
    void createTenantRequiresNameBeforeCallingService() throws Exception {
        TenantGrpcService tenantGrpcService = mock(TenantGrpcService.class);
        LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean();
        validator.afterPropertiesSet();

        try {
            MockMvc mockMvc = MockMvcBuilders.standaloneSetup(
                            new IdentityInterHubController(tenantGrpcService))
                    .setValidator(validator)
                    .build();

            mockMvc.perform(post("/api/identity-inter-hub/identity/create-tenant")
                            .contentType("application/json")
                            .content("{\"name\":\" \"}"))
                    .andExpect(status().isBadRequest());

            verifyNoInteractions(tenantGrpcService);
        } finally {
            validator.close();
        }
    }

    @Test
    void createTenantAllowsOmittedOptionalFieldsAndKeepsRequestKeys() throws Exception {
        TenantGrpcService tenantGrpcService = mock(TenantGrpcService.class);
        when(tenantGrpcService.createTenant("Acme", null, null, null, null))
                .thenReturn(TenantResponse.newBuilder().setId("42").setName("Acme").build());
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new IdentityInterHubController(tenantGrpcService))
                .setMessageConverters(new MappingJackson2HttpMessageConverter(new JacksonConfig().objectMapper()))
                .build();

        mockMvc.perform(post("/api/identity-inter-hub/identity/create-tenant")
                        .contentType("application/json")
                        .content("{\"name\":\"Acme\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.id").value("42"))
                .andExpect(jsonPath("$.data.name").value("Acme"));

        verify(tenantGrpcService).createTenant("Acme", null, null, null, null);
    }
}
