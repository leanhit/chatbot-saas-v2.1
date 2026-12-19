package com.chatbot.core.identity.controller;

import com.chatbot.core.identity.service.AuthService;
import com.chatbot.core.identity.service.JwtService;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class LogoutByTokenRequestValidationTest {

    @Test
    void logoutByTokenRejectsMissingOrBlankTokenBeforeService() throws Exception {
        AuthService authService = mock(AuthService.class);
        LocalValidatorFactoryBean validator = createValidator();

        try {
            MockMvc mockMvc = createMockMvc(authService, validator);
            mockMvc.perform(post("/api/auth/logout-by-token")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{}"))
                    .andExpect(status().isBadRequest());
            mockMvc.perform(post("/api/auth/logout-by-token")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"token\":\" \"}"))
                    .andExpect(status().isBadRequest());

            verifyNoInteractions(authService);
        } finally {
            validator.close();
        }
    }

    @Test
    void logoutByTokenKeepsTokenRequestAndSuccessResponse() throws Exception {
        AuthService authService = mock(AuthService.class);
        LocalValidatorFactoryBean validator = createValidator();

        try {
            MockMvc mockMvc = createMockMvc(authService, validator);
            mockMvc.perform(post("/api/auth/logout-by-token")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"token\":\"access-token\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true))
                    .andExpect(jsonPath("$.data").value("Token revoked successfully"));

            verify(authService).logoutByToken("access-token");
        } finally {
            validator.close();
        }
    }

    private LocalValidatorFactoryBean createValidator() {
        LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean();
        validator.afterPropertiesSet();
        return validator;
    }

    private MockMvc createMockMvc(AuthService authService, LocalValidatorFactoryBean validator) {
        return MockMvcBuilders.standaloneSetup(new AuthController(authService, mock(JwtService.class)))
                .setValidator(validator)
                .build();
    }
}
