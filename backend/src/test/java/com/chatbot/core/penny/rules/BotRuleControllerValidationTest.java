package com.chatbot.core.penny.rules;

import com.chatbot.core.penny.repository.PennyBotRepository;
import com.chatbot.core.tenant.service.TenantPermissionValidator;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;

import java.util.UUID;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class BotRuleControllerValidationTest {

    @Test
    void createAndUpdateRejectInvalidRequestsBeforeControllerDependencies() throws Exception {
        BotRuleManager botRuleManager = mock(BotRuleManager.class);
        TenantPermissionValidator permissionValidator = mock(TenantPermissionValidator.class);
        PennyBotRepository pennyBotRepository = mock(PennyBotRepository.class);
        BotRuleController controller = new BotRuleController(
                botRuleManager, permissionValidator, pennyBotRepository);
        LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean();
        validator.afterPropertiesSet();
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setValidator(validator)
                .build();

        try {
            mockMvc.perform(post("/api/penny/bots/{botId}/rules", UUID.randomUUID())
                            .contentType("application/json")
                            .content("{}"))
                    .andExpect(status().isBadRequest());

            mockMvc.perform(put("/api/penny/bots/{botId}/rules/{ruleId}",
                            UUID.randomUUID(), UUID.randomUUID())
                            .contentType("application/json")
                            .content("{\"priority\":101}"))
                    .andExpect(status().isBadRequest());

            verifyNoInteractions(botRuleManager, permissionValidator, pennyBotRepository);
        } finally {
            validator.close();
        }
    }
}
