package com.chatbot.core.payment.controller;

import com.chatbot.core.payment.transaction.controller.PublicSimplePaymentController;
import com.chatbot.core.payment.transaction.dto.DepositRequest;
import com.chatbot.core.payment.transaction.dto.DepositResponse;
import com.chatbot.core.payment.transaction.exception.PaymentNotFoundException;
import com.chatbot.core.payment.transaction.service.PaymentContextService;
import com.chatbot.core.payment.transaction.service.SimplePaymentService;
import com.chatbot.core.kernel.tenant.exception.InsufficientPermissionException;
import com.chatbot.core.kernel.tenant.TenantPermissionValidator;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.util.Collections;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class PublicSimplePaymentControllerTest {

    private MockMvc mockMvc;
    private ObjectMapper objectMapper = new ObjectMapper();

    @Mock
    private SimplePaymentService simplePaymentService;

    @Mock
    private PaymentContextService paymentContextService;

    @Mock
    private TenantPermissionValidator tenantPermissionValidator;

    @InjectMocks
    private PublicSimplePaymentController controller;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(controller, "paymentContextService", paymentContextService);
        ReflectionTestUtils.setField(controller, "tenantPermissionValidator", tenantPermissionValidator);
        mockMvc = MockMvcBuilders.standaloneSetup(controller).build();

        // Mock SecurityContext manually since we are using standalone setup
        SecurityContextHolder.getContext().setAuthentication(
            new UsernamePasswordAuthenticationToken("testuser@example.com", "password", Collections.emptyList())
        );
    }

    @Test
    void testCreateDepositEndpoint() throws Exception {
        DepositRequest request = DepositRequest.builder().amount(new BigDecimal("50000")).currency("VND").build();
        when(paymentContextService.extractUserId("testuser@example.com")).thenReturn(7L);
        when(paymentContextService.extractTenantId(any())).thenReturn(9L);
        when(tenantPermissionValidator.isOwner(9L, "testuser@example.com")).thenReturn(true);
        when(simplePaymentService.createDeposit(any(), any(), any()))
            .thenReturn(new DepositResponse());

        mockMvc.perform(post("/api/public/payment/deposit")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
               .andExpect(status().isOk())
               .andExpect(jsonPath("$.success").value(true));
    }

    @Test
    void publicSseReturnsJsonUnauthorizedResponseWithoutAuthentication() throws Exception {
        SecurityContextHolder.clearContext();

        mockMvc.perform(get("/api/public/payment/events/REF-1")
                .accept(MediaType.TEXT_EVENT_STREAM))
               .andExpect(status().isUnauthorized())
               .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
               .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    void publicSseReturnsJsonForbiddenResponseWithoutTenantAccess() throws Exception {
        when(paymentContextService.extractUserId("testuser@example.com")).thenReturn(7L);
        when(paymentContextService.extractTenantId(any())).thenReturn(9L);
        doThrow(new InsufficientPermissionException("Tenant access denied"))
            .when(paymentContextService).validateTenantAccess(7L, 9L);

        mockMvc.perform(get("/api/public/payment/events/REF-1")
                .accept(MediaType.TEXT_EVENT_STREAM))
               .andExpect(status().isForbidden())
               .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
               .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    void publicSseReturnsJsonNotFoundResponseForUnknownPayment() throws Exception {
        when(paymentContextService.extractUserId("testuser@example.com")).thenReturn(7L);
        when(paymentContextService.extractTenantId(any())).thenReturn(9L);
        when(simplePaymentService.getPaymentByReferenceAndTenant("REF-1", 9L))
            .thenThrow(new PaymentNotFoundException("REF-1"));

        mockMvc.perform(get("/api/public/payment/events/REF-1")
                .accept(MediaType.TEXT_EVENT_STREAM))
               .andExpect(status().isNotFound())
               .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
               .andExpect(jsonPath("$.success").value(false));
    }
}
