package com.chatbot.core.tenant.controller;

import com.chatbot.core.tenant.mapper.TenantWebhookMapper;
import com.chatbot.core.tenant.service.TenantWebhookService;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class TenantWebhookControllerValidationTest {

    @Test
    void createWebhookRejectsBlankUrlAndOversizedSecretBeforeService() throws Exception {
        TenantWebhookService service = mock(TenantWebhookService.class);
        TenantWebhookController controller = new TenantWebhookController(
                service, mock(TenantWebhookMapper.class));
        LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean();
        validator.afterPropertiesSet();
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setValidator(validator)
                .build();

        try {
            mockMvc.perform(post("/api/tenant/webhooks")
                            .contentType("application/json")
                            .content("{\"url\":\" \"}"))
                    .andExpect(status().isBadRequest());
            mockMvc.perform(post("/api/tenant/webhooks")
                            .contentType("application/json")
                            .content("{\"url\":\"https://example.test\",\"secret\":\""
                                    + "x".repeat(256) + "\"}"))
                    .andExpect(status().isBadRequest());
            verifyNoInteractions(service);
        } finally {
            validator.close();
        }
    }
}
