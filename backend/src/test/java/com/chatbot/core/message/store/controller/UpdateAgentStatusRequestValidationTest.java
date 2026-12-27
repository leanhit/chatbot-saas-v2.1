package com.chatbot.core.message.store.controller;

import com.chatbot.core.membership.repository.TenantMemberRepository;
import com.chatbot.core.message.store.dto.UpdateAgentStatusRequest;
import com.chatbot.core.message.store.mapper.AgentMapper;
import com.chatbot.core.message.store.service.AgentConversationStatsService;
import com.chatbot.core.message.store.service.AgentProvisioningService;
import com.chatbot.core.message.store.service.AgentService;
import com.chatbot.core.kernel.tenant.TenantContext;
import com.chatbot.core.tenant.service.TenantPermissionValidator;
import com.chatbot.core.user.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class UpdateAgentStatusRequestValidationTest {

    @Test
    void missingOrBlankStatusIsRejectedBeforePermissionAndServiceLookups() throws Exception {
        AgentService agentService = mock(AgentService.class);
        TenantPermissionValidator permissionValidator = mock(TenantPermissionValidator.class);
        LocalValidatorFactoryBean validator = createValidator();
        TenantContext.setTenantId(10L);

        try {
            AgentController controller = new AgentController(
                    agentService,
                    mock(AgentMapper.class),
                    mock(AgentProvisioningService.class),
                    mock(AgentConversationStatsService.class),
                    permissionValidator,
                    mock(TenantMemberRepository.class),
                    mock(UserRepository.class));
            MockMvc mockMvc = MockMvcBuilders.standaloneSetup(controller)
                    .setValidator(validator)
                    .build();

            mockMvc.perform(patch("/api/agents/7/status")
                            .contentType("application/json")
                            .content("{}"))
                    .andExpect(status().isBadRequest());
            mockMvc.perform(patch("/api/agents/7/status")
                            .contentType("application/json")
                            .content("{\"status\":\" \"}"))
                    .andExpect(status().isBadRequest());

            verifyNoInteractions(agentService, permissionValidator);
        } finally {
            TenantContext.clear();
            validator.close();
        }
    }

    @Test
    void statusRequestRetainsStringEnumContract() throws Exception {
        LocalValidatorFactoryBean validator = createValidator();
        try {
            assertTrue(validator.getValidator()
                    .validate(new UpdateAgentStatusRequest("ONLINE"))
                    .isEmpty());
        } finally {
            validator.close();
        }
    }

    private LocalValidatorFactoryBean createValidator() {
        LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean();
        validator.afterPropertiesSet();
        return validator;
    }
}
