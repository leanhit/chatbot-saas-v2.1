package com.chatbot.core.tenant.controller;

import com.chatbot.core.tenant.mapper.TenantApiKeyMapper;
import com.chatbot.core.tenant.service.TenantApiKeyService;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class TenantApiKeyControllerValidationTest {

    @Test
    void createApiKeyRejectsInvalidNameBeforeCallingService() throws Exception {
        TenantApiKeyService service = mock(TenantApiKeyService.class);
        TenantApiKeyMapper mapper = mock(TenantApiKeyMapper.class);
        TenantApiKeyController controller = new TenantApiKeyController(service, mapper);
        LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean();
        validator.afterPropertiesSet();
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setValidator(validator)
                .build();

        try {
            mockMvc.perform(post("/api/tenant/api-keys")
                            .contentType("application/json")
                            .content("{\"name\":\" \"}"))
                    .andExpect(status().isBadRequest());
            mockMvc.perform(post("/api/tenant/api-keys")
                            .contentType("application/json")
                            .content("{\"name\":\"" + "x".repeat(256) + "\"}"))
                    .andExpect(status().isBadRequest());
            verifyNoInteractions(service);
        } finally {
            validator.close();
        }
    }
}
