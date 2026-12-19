package com.chatbot.core.tenant.controller;

import com.chatbot.core.tenant.service.IdentityGrpcService;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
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

class TenantInterHubControllerValidationTest {

    @Test
    void validateEndpointsRejectBlankFieldsBeforeCallingIdentityService() throws Exception {
        IdentityGrpcService identityGrpcService = mock(IdentityGrpcService.class);
        LocalValidatorFactoryBean validator = createValidator();

        try {
            MockMvc mockMvc = createMockMvc(identityGrpcService, validator);
            mockMvc.perform(post("/api/tenant-inter-hub/tenant/validate-token")
                            .header("X-Internal-Secret", "test-secret")
                            .contentType("application/json")
                            .content("{\"token\":\" \"}"))
                    .andExpect(status().isBadRequest());
            mockMvc.perform(post("/api/tenant-inter-hub/tenant/validate-user")
                            .header("X-Internal-Secret", "test-secret")
                            .contentType("application/json")
                            .content("{\"userId\":\"\"}"))
                    .andExpect(status().isBadRequest());

            verifyNoInteractions(identityGrpcService);
        } finally {
            validator.close();
        }
    }

    @Test
    void validateEndpointsKeepRequestAndResponseContract() throws Exception {
        IdentityGrpcService identityGrpcService = mock(IdentityGrpcService.class);
        when(identityGrpcService.validateToken("token-value")).thenReturn(true);
        when(identityGrpcService.validateUser("42")).thenReturn(true);
        LocalValidatorFactoryBean validator = createValidator();

        try {
            MockMvc mockMvc = createMockMvc(identityGrpcService, validator);
            mockMvc.perform(post("/api/tenant-inter-hub/tenant/validate-token")
                            .header("X-Internal-Secret", "test-secret")
                            .contentType("application/json")
                            .content("{\"token\":\"token-value\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true))
                    .andExpect(jsonPath("$.data.valid").value(true))
                    .andExpect(jsonPath("$.data.message").value("Token hợp lệ"));
            mockMvc.perform(post("/api/tenant-inter-hub/tenant/validate-user")
                            .header("X-Internal-Secret", "test-secret")
                            .contentType("application/json")
                            .content("{\"userId\":\"42\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true))
                    .andExpect(jsonPath("$.data.valid").value(true))
                    .andExpect(jsonPath("$.data.userId").value("42"))
                    .andExpect(jsonPath("$.data.message").value("User hợp lệ"));

            verify(identityGrpcService).validateToken("token-value");
            verify(identityGrpcService).validateUser("42");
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
            IdentityGrpcService identityGrpcService,
            LocalValidatorFactoryBean validator) {
        TenantInterHubController controller = new TenantInterHubController(identityGrpcService);
        ReflectionTestUtils.setField(controller, "internalApiKey", "test-secret");
        return MockMvcBuilders.standaloneSetup(controller)
                .setValidator(validator)
                .build();
    }
}
