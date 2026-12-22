package com.chatbot.core.payment.transaction.controller;

import com.chatbot.config.JacksonConfig;
import com.chatbot.core.payment.transaction.dto.PaymentStatusResponse;
import com.chatbot.core.payment.transaction.service.PaymentCancellationService;
import com.chatbot.core.payment.transaction.service.PaymentContextService;
import com.chatbot.core.payment.transaction.service.PaymentRefundService;
import com.chatbot.core.payment.transaction.service.PaymentRetryService;
import com.chatbot.core.payment.transaction.service.PaymentSseService;
import com.chatbot.core.payment.transaction.service.SimplePaymentService;
import com.chatbot.core.tenant.service.TenantPermissionValidator;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.startsWith;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class PaymentSimulationRequestContractTest {

    @Test
    void simulationIsNotFoundWhenFeatureFlagIsDisabled() throws Exception {
        SimplePaymentService service = mock(SimplePaymentService.class);
        SimplePaymentController controller = new SimplePaymentController(
                service,
                mock(PaymentSseService.class),
                mock(PaymentContextService.class),
                mock(PaymentCancellationService.class),
                mock(PaymentRefundService.class),
                mock(PaymentRetryService.class),
                mock(TenantPermissionValidator.class));
        MockMvc mockMvc = createMockMvc(controller);

        mockMvc.perform(post("/api/simple-payment/test/simulate-payment")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"referenceCode\":\"REF-42\",\"amount\":25.00}"))
                .andExpect(status().isNotFound());
        verifyNoInteractions(service);
    }

    @Test
    void simulationAliasesKeepReferenceCodeAndAmountPayload() throws Exception {
        SimplePaymentService simplePaymentService = mock(SimplePaymentService.class);
        com.chatbot.core.payment.transaction.model.SimplePayment payment =
                com.chatbot.core.payment.transaction.model.SimplePayment.builder()
                        .referenceCode("REF-42")
                        .amount(new BigDecimal("25.00"))
                        .build();
        when(simplePaymentService.getPaymentByReference("REF-42")).thenReturn(payment);
        when(simplePaymentService.completePayment(eq("REF-42"), startsWith("SIM"))).thenReturn(true);
        when(simplePaymentService.checkPaymentStatus("REF-42"))
                .thenReturn(PaymentStatusResponse.builder()
                        .referenceCode("REF-42")
                        .status("PENDING")
                        .amount(new BigDecimal("25.00"))
                        .build());
        MockMvc simplePaymentMvc = createSimplePaymentMockMvc(simplePaymentService);
        String request = "{\"referenceCode\":\"REF-42\",\"amount\":25.00}";

        assertSimulationResponse(simplePaymentMvc, "/api/simple-payment/test/simulate-payment", request);
        assertSimulationResponse(simplePaymentMvc, "/api/simple-payment/simulate-payment", request);

        verify(simplePaymentService, times(2))
                .completePayment(eq("REF-42"), startsWith("SIM"));
        verify(simplePaymentService, times(2)).checkPaymentStatus("REF-42");
    }

    @Test
    void publicSimulationRouteIsRemoved() throws Exception {
        MockMvc publicPaymentMvc = createMockMvc(new PublicSimplePaymentController(
                mock(SimplePaymentService.class), mock(PaymentSseService.class)));

        publicPaymentMvc.perform(post("/api/public/simple-payment/test/simulate-payment")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"referenceCode\":\"REF-42\",\"amount\":25.00}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void bankInfoWriteRouteIsRemoved() throws Exception {
        MockMvc mockMvc = createSimplePaymentMockMvc(mock(SimplePaymentService.class));

        mockMvc.perform(put("/api/simple-payment/admin/bank-info")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"accountNumber\":\"1234567890\"}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void invalidSimulationRequestsAreRejectedBeforePaymentLookup() throws Exception {
        SimplePaymentService simplePaymentService = mock(SimplePaymentService.class);
        MockMvc mockMvc = createSimplePaymentMockMvc(simplePaymentService);

        for (String request : new String[] {
                "{\"amount\":25.00}",
                "{\"referenceCode\":\"   \",\"amount\":25.00}",
                "{\"referenceCode\":\"REF-42\"}",
                "{\"referenceCode\":\"REF-42\",\"amount\":0}"
        }) {
            mockMvc.perform(post("/api/simple-payment/test/simulate-payment")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(request))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.success").value(false))
                    .andExpect(jsonPath("$.message")
                            .value("Request validation failed"));
        }

        verifyNoInteractions(simplePaymentService);
    }

    @Test
    void amountMismatchIsRejectedWithoutCompletingPayment() throws Exception {
        SimplePaymentService service = mock(SimplePaymentService.class);
        when(service.getPaymentByReference("REF-42"))
                .thenReturn(com.chatbot.core.payment.transaction.model.SimplePayment.builder()
                        .referenceCode("REF-42")
                        .amount(new BigDecimal("25.00"))
                        .build());

        createSimplePaymentMockMvc(service)
                .perform(post("/api/simple-payment/test/simulate-payment")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"referenceCode\":\"REF-42\",\"amount\":24.00}"))
                .andExpect(status().isBadRequest());

        verify(service, org.mockito.Mockito.never()).completePayment(
                org.mockito.ArgumentMatchers.anyString(), org.mockito.ArgumentMatchers.anyString());
    }

    private void assertSimulationResponse(MockMvc mockMvc, String path, String request) throws Exception {
        mockMvc.perform(post(path)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.referenceCode").value("REF-42"))
                .andExpect(jsonPath("$.data.payment.referenceCode").value("REF-42"));
    }

    private MockMvc createSimplePaymentMockMvc(SimplePaymentService service) {
        SimplePaymentController controller = new SimplePaymentController(
                service,
                mock(PaymentSseService.class),
                mock(PaymentContextService.class),
                mock(PaymentCancellationService.class),
                mock(PaymentRefundService.class),
                mock(PaymentRetryService.class),
                mock(TenantPermissionValidator.class));
        ReflectionTestUtils.setField(controller, "paymentSimulationEnabled", true);
        return createMockMvc(controller);
    }

    private MockMvc createMockMvc(Object controller) {
        return MockMvcBuilders.standaloneSetup(controller)
                .setMessageConverters(new MappingJackson2HttpMessageConverter(new JacksonConfig().objectMapper()))
                .build();
    }
}
