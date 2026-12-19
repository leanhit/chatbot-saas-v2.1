package com.chatbot.core.identity;

import com.chatbot.core.identity.controller.AuthController;
import com.chatbot.core.identity.dto.LoginRequest;
import com.chatbot.core.identity.dto.RegisterRequest;
import com.chatbot.core.identity.dto.UserResponse;
import com.chatbot.core.identity.dto.AuthUserResponse;
import com.chatbot.core.identity.service.AuthService;
import com.chatbot.core.identity.service.JwtService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.springframework.test.web.servlet.setup.MockMvcBuilders.standaloneSetup;

public class AuthControllerTestSimple {

    private MockMvc mockMvc;
    
    @Mock
    private AuthService authService;

    @Mock
    private JwtService jwtService;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private LocalValidatorFactoryBean validator;

    @BeforeEach
    public void setUp() {
        MockitoAnnotations.openMocks(this);
        AuthController authController = new AuthController(authService, jwtService);
        validator = new LocalValidatorFactoryBean();
        validator.afterPropertiesSet();
        this.mockMvc = standaloneSetup(authController).setValidator(validator).build();
    }

    @AfterEach
    public void tearDown() {
        validator.destroy();
    }

    @Test
    public void testLogin_Success() throws Exception {
        // Given
        LoginRequest loginRequest = LoginRequest.builder().email("test@example.com").password("password").build();

        AuthUserResponse mockUserDto = new AuthUserResponse(1L, "test@example.com", "USER");
        UserResponse mockResponse = new UserResponse("mock-jwt-token", "mock-refresh-token", mockUserDto);

        // Mock response
        when(authService.login(any(LoginRequest.class)))
            .thenReturn(mockResponse);

        // When & Then
        mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(loginRequest)))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.data.token").value("mock-jwt-token"))
                .andExpect(jsonPath("$.data.refreshToken").value("mock-refresh-token"))
                .andExpect(jsonPath("$.data.user.id").value(1))
                .andExpect(jsonPath("$.data.user.email").value("test@example.com"))
                .andExpect(jsonPath("$.data.user.systemRole").value("USER"));
    }

    @Test
    public void testLogin_RejectsInvalidRequest() throws Exception {
        mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"invalid\",\"password\":\"\"}"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(authService);
    }

    @Test
    public void testRegister_Success() throws Exception {
        // Given
        RegisterRequest registerRequest = RegisterRequest.builder().email("test@example.com").password("Password123@").confirmPassword("Password123@").build();

        AuthUserResponse mockUserDto = new AuthUserResponse(1L, "test@example.com", "USER");
        UserResponse mockResponse = new UserResponse("mock-jwt-token", "mock-refresh-token", mockUserDto);

        // Mock response
        when(authService.register(any(RegisterRequest.class)))
            .thenReturn(mockResponse);

        // When & Then
        mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(registerRequest)))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON));
    }
}
