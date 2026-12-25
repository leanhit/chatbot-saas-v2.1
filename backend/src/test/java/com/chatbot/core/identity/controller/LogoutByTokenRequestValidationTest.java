package com.chatbot.core.identity.controller;

import com.chatbot.core.identity.security.CustomUserDetails;
import com.chatbot.core.identity.service.AuthService;
import com.chatbot.core.identity.service.JwtService;
import com.chatbot.core.user.model.User;
import org.junit.jupiter.api.Test;
import org.springframework.core.MethodParameter;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class LogoutByTokenRequestValidationTest {

    @Test
    void logoutByTokenRejectsMissingOrBlankTokenBeforeService() throws Exception {
        AuthService authService = mock(AuthService.class);
        JwtService jwtService = mock(JwtService.class);
        LocalValidatorFactoryBean validator = createValidator();

        try {
            MockMvc mockMvc = createMockMvc(authService, jwtService, validator, "user@test.com");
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
        JwtService jwtService = mock(JwtService.class);
        when(jwtService.extractEmail("access-token")).thenReturn("user@test.com");
        LocalValidatorFactoryBean validator = createValidator();

        try {
            MockMvc mockMvc = createMockMvc(authService, jwtService, validator, "user@test.com");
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

    @Test
    void logoutByTokenRejectsTokenOwnedByAnotherUser() throws Exception {
        AuthService authService = mock(AuthService.class);
        JwtService jwtService = mock(JwtService.class);
        when(jwtService.extractEmail("victim-token")).thenReturn("victim@test.com");
        LocalValidatorFactoryBean validator = createValidator();

        try {
            MockMvc mockMvc = createMockMvc(authService, jwtService, validator, "attacker@test.com");
            mockMvc.perform(post("/api/auth/logout-by-token")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"token\":\"victim-token\"}"))
                    .andExpect(status().isForbidden());

            verifyNoInteractions(authService);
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
            AuthService authService,
            JwtService jwtService,
            LocalValidatorFactoryBean validator,
            String callerEmail) {
        User user = new User();
        user.setEmail(callerEmail);
        CustomUserDetails principal = new CustomUserDetails(user);
        HandlerMethodArgumentResolver principalResolver = new HandlerMethodArgumentResolver() {
            @Override
            public boolean supportsParameter(MethodParameter parameter) {
                return parameter.hasParameterAnnotation(AuthenticationPrincipal.class);
            }

            @Override
            public Object resolveArgument(
                    MethodParameter parameter,
                    ModelAndViewContainer mavContainer,
                    NativeWebRequest webRequest,
                    WebDataBinderFactory binderFactory) {
                return principal;
            }
        };
        return MockMvcBuilders.standaloneSetup(new AuthController(authService, jwtService))
                .setCustomArgumentResolvers(principalResolver)
                .setValidator(validator)
                .build();
    }
}
