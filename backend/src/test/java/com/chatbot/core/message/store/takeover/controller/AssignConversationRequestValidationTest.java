package com.chatbot.core.message.store.takeover.controller;

import com.chatbot.core.message.store.takeover.dto.AssignConversationRequest;
import com.chatbot.core.message.store.takeover.mapper.TakeoverResponseMapper;
import com.chatbot.core.message.store.takeover.service.TakeoverService;
import com.chatbot.core.message.store.takeover.websocket.TakeoverWebSocketHandler;
import com.chatbot.core.message.store.repository.ConversationRepository;
import com.chatbot.core.message.store.service.ConversationService;
import com.chatbot.core.message.store.service.MessageService;
import com.chatbot.core.tenant.service.TenantPermissionValidator;
import com.chatbot.core.kernel.tenant.TenantAccessGuard;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AssignConversationRequestValidationTest {

    @Test
    void nullAgentIdRemainsValidForReleasingAssignment() {
        LocalValidatorFactoryBean validator = createValidator();
        try {
            assertTrue(validator.getValidator()
                    .validate(new AssignConversationRequest(null))
                    .isEmpty());
        } finally {
            validator.close();
        }
    }

    @Test
    void nonPositiveAgentIdIsRejectedBeforeConversationLookup() throws Exception {
        ConversationRepository conversationRepository = mock(ConversationRepository.class);
        TenantPermissionValidator permissionValidator = mock(TenantPermissionValidator.class);
        LocalValidatorFactoryBean validator = createValidator();

        try {
            TakeoverController controller = new TakeoverController(
                    mock(TakeoverService.class),
                    mock(TakeoverWebSocketHandler.class),
                    mock(ObjectMapper.class),
                    mock(MessageService.class),
                    mock(ConversationService.class),
                    conversationRepository,
                    mock(TakeoverResponseMapper.class),
                    permissionValidator,
                    mock(TenantAccessGuard.class));
            MockMvc mockMvc = MockMvcBuilders.standaloneSetup(controller)
                    .setValidator(validator)
                    .build();

            mockMvc.perform(post("/api/takeover/15/assign")
                            .contentType("application/json")
                            .content("{\"agentId\":0}"))
                    .andExpect(status().isBadRequest());

            verifyNoInteractions(conversationRepository, permissionValidator);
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
