package com.chatbot.core.payment.plan.controller;

import com.chatbot.core.payment.plan.dto.DiscountValidationRequest;
import com.chatbot.core.payment.plan.mapper.DiscountMapper;
import com.chatbot.core.payment.plan.service.DiscountService;
import com.chatbot.core.payment.plan.service.DiscountService.DiscountValidationResult;
import com.chatbot.core.payment.transaction.service.PaymentContextService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.AfterEach;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.math.BigDecimal;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class DiscountValidationRequestContractTest {

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void postValidationUsesAuthenticatedUserInsteadOfRequestUserId() throws Exception {
        DiscountService discountService = mock(DiscountService.class);
        PaymentContextService paymentContextService = mock(PaymentContextService.class);
        UserDetails principal = authenticatedUser();
        when(paymentContextService.extractUserId(principal)).thenReturn(42L);
        when(discountService.validateDiscount(
                "SAVE10", 42L, new BigDecimal("12.50"), "basic"))
                .thenReturn(DiscountValidationResult.invalid("Invalid discount"));
        MockMvc mockMvc = createMockMvc(discountService, paymentContextService, principal);

        mockMvc.perform(post("/api/v1/discounts/validate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"SAVE10\",\"userId\":99,\"amount\":12.50,\"packageId\":\"basic\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.valid").value(false))
                .andExpect(jsonPath("$.data.error").value("Invalid discount"));

        verify(discountService).validateDiscount("SAVE10", 42L, new BigDecimal("12.50"), "basic");
    }

    @Test
    void getValidationIgnoresSuppliedUserIdAndUsesAuthenticatedUser() throws Exception {
        DiscountService discountService = mock(DiscountService.class);
        PaymentContextService paymentContextService = mock(PaymentContextService.class);
        UserDetails principal = authenticatedUser();
        when(paymentContextService.extractUserId(principal)).thenReturn(42L);
        when(discountService.validateDiscount("SAVE10", 42L, new BigDecimal("12.50"), "basic"))
                .thenReturn(DiscountValidationResult.invalid("Invalid discount"));
        MockMvc mockMvc = createMockMvc(discountService, paymentContextService, principal);

        mockMvc.perform(get("/api/v1/discounts/validate")
                        .param("code", "SAVE10")
                        .param("userId", "99")
                        .param("amount", "12.50")
                        .param("packageId", "basic"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.valid").value(false));

        verify(discountService).validateDiscount("SAVE10", 42L, new BigDecimal("12.50"), "basic");
    }

    @Test
    void postValidationRejectsMissingCodeOrAmount() throws Exception {
        DiscountService discountService = mock(DiscountService.class);
        PaymentContextService paymentContextService = mock(PaymentContextService.class);
        UserDetails principal = authenticatedUser();
        when(paymentContextService.extractUserId(principal)).thenReturn(42L);
        MockMvc mockMvc = createMockMvc(discountService, paymentContextService, principal);

        mockMvc.perform(post("/api/v1/discounts/validate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void postValidationRejectsNonPositiveAmount() throws Exception {
        DiscountService discountService = mock(DiscountService.class);
        PaymentContextService paymentContextService = mock(PaymentContextService.class);
        UserDetails principal = authenticatedUser();
        when(paymentContextService.extractUserId(principal)).thenReturn(42L);
        MockMvc mockMvc = createMockMvc(discountService, paymentContextService, principal);

        mockMvc.perform(post("/api/v1/discounts/validate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"SAVE10\",\"amount\":0}"))
                .andExpect(status().isBadRequest());
    }

    private MockMvc createMockMvc(
            DiscountService discountService,
            PaymentContextService paymentContextService,
            UserDetails principal) {
        var context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(new UsernamePasswordAuthenticationToken(
            principal, null, principal.getAuthorities()));
        SecurityContextHolder.setContext(context);
        return MockMvcBuilders.standaloneSetup(
                        new DiscountController(
                            discountService, mock(DiscountMapper.class), paymentContextService))
                .setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
                .build();
    }

    private UserDetails authenticatedUser() {
        return User.withUsername("discount-user@example.test")
            .password("unused")
            .roles("USER")
            .build();
    }
}
