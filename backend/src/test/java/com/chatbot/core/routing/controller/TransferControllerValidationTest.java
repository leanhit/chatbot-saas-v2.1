package com.chatbot.core.routing.controller;

import com.chatbot.core.routing.service.TransferService;
import com.chatbot.core.tenant.service.TenantPermissionValidator;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class TransferControllerValidationTest {

    @Test
    void createTransferRejectsMissingRequiredIdsBeforeService() throws Exception {
        TransferService transferService = mock(TransferService.class);
        TenantPermissionValidator permissionValidator = mock(TenantPermissionValidator.class);
        TransferController controller = new TransferController(transferService, permissionValidator);
        LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean();
        validator.afterPropertiesSet();
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setValidator(validator)
                .build();

        try {
            mockMvc.perform(post("/api/routing/transfers")
                            .contentType("application/json")
                            .content("{}"))
                    .andExpect(status().isBadRequest());

            verifyNoInteractions(transferService, permissionValidator);
        } finally {
            validator.close();
        }
    }
}
