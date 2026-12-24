package com.chatbot.core.user.controller;

import com.chatbot.core.tenant.service.TenantPackageService;
import com.chatbot.core.tenant.service.TenantPermissionValidator;
import com.chatbot.core.membership.repository.TenantMemberRepository;
import com.chatbot.core.user.dto.UserRequest;
import com.chatbot.core.user.mapper.UserMapper;
import com.chatbot.core.user.service.UserService;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class UserRequestValidationTest {

    @Test
    void profileFieldsStayOptionalAndOversizedPhoneIsRejectedOnCurrentAndLegacyRoutes() throws Exception {
        UserService userService = mock(UserService.class);
        UserController controller = new UserController(
                userService,
                mock(UserMapper.class),
                mock(TenantPackageService.class),
                mock(TenantPermissionValidator.class),
                mock(TenantMemberRepository.class));
        LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean();
        validator.afterPropertiesSet();
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setValidator(validator)
                .build();

        try {
            assertTrue(validator.getValidator().validate(UserRequest.builder().build()).isEmpty());
            assertTrue(validator.getValidator().validate(
                    UserRequest.builder().phoneNumber("x".repeat(50)).build()).isEmpty());

            String body = "{\"phoneNumber\":\"" + "x".repeat(51) + "\"}";
            mockMvc.perform(put("/api/users/me")
                            .contentType("application/json")
                            .content(body))
                    .andExpect(status().isBadRequest());
            mockMvc.perform(put("/api/users/v1/user-info/me")
                            .contentType("application/json")
                            .content(body))
                    .andExpect(status().isBadRequest());
            verifyNoInteractions(userService);
        } finally {
            validator.close();
        }
    }
}
