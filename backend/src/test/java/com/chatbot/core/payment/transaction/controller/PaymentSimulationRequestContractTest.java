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

import java.math.BigDecimal;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.startsWith;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class PaymentSimulationRequestContractTest {

    @Test
    void bothSimulationEndpointsKeepReferenceCodeAndAmountPayload() throws Exception {
        SimplePaymentService simplePaymentService = mock(SimplePaymentService.class);
        when(simplePaymentService.checkPaymentStatus("REF-42"))
                .thenReturn(PaymentStatusResponse.builder()
                        .referenceCode("REF-42")
                        .status("PENDING")
                        .amount(new BigDecimal("25.00"))
                        .build());
        MockMvc simplePaymentMvc = createSimplePaymentMockMvc(simplePaymentService);
        MockMvc publicPaymentMvc = createPublicPaymentMockMvc(simplePaymentService);
        String request = "{\"referenceCode\":\"REF-42\",\"amount\":25.00}";

        assertSimulationResponse(simplePaymentMvc, "/api/simple-payment/test/simulate-payment", request);
        assertSimulationResponse(publicPaymentMvc, "/api/public/simple-payment/test/simulate-payment", request);

        verify(simplePaymentService, times(2))
                .completePayment(eq("REF-42"), startsWith("SIM"));
        verify(simplePaymentService, times(2)).checkPaymentStatus("REF-42");
    }

    @Test
    void missingReferenceCodeKeepsBadRequestResponseWithoutPaymentSideEffects() throws Exception {
        SimplePaymentService simplePaymentService = mock(SimplePaymentService.class);
        MockMvc mockMvc = createSimplePaymentMockMvc(simplePaymentService);

        mockMvc.perform(post("/api/simple-payment/test/simulate-payment")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\":25.00}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("referenceCode is required"));

        verifyNoInteractions(simplePaymentService);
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
        return createMockMvc(controller);
    }

    private MockMvc createPublicPaymentMockMvc(SimplePaymentService service) {
        return createMockMvc(new PublicSimplePaymentController(service, mock(PaymentSseService.class)));
    }

    private MockMvc createMockMvc(Object controller) {
        return MockMvcBuilders.standaloneSetup(controller)
                .setMessageConverters(new MappingJackson2HttpMessageConverter(new JacksonConfig().objectMapper()))
                .build();
    }
}
