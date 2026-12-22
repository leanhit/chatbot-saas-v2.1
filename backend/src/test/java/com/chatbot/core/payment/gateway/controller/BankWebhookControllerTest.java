package com.chatbot.core.payment.gateway.controller;

import com.chatbot.core.payment.gateway.config.PaymentBankApiConfig;
import com.chatbot.core.payment.transaction.model.PaymentStatus;
import com.chatbot.core.payment.transaction.model.SimplePayment;
import com.chatbot.core.payment.transaction.service.SimplePaymentService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class BankWebhookControllerTest {
    private SimplePaymentService simplePaymentService;
    private PaymentBankApiConfig bankApiConfig;
    private BankWebhookController controller;

    @BeforeEach
    void setUp() {
        simplePaymentService = mock(SimplePaymentService.class);
        bankApiConfig = new PaymentBankApiConfig();
        bankApiConfig.setProvider("sepay");
        bankApiConfig.setWebhookSecret("test-webhook-secret");
        bankApiConfig.setApiKey("test-api-key");
        controller = new BankWebhookController(
            simplePaymentService, bankApiConfig, new ObjectMapper());
    }

    @Test
    void acceptsApiKeyAndCompletesPayment() {
        String body = "{\"content\":\"PAYABC123DEF456\",\"amount\":200000,\"transactionId\":\"FT001\"}";
        when(simplePaymentService.getPaymentByReference("PAYABC123DEF456"))
            .thenReturn(SimplePayment.builder()
                .referenceCode("PAYABC123DEF456")
                .amount(new BigDecimal("200000"))
                .status(PaymentStatus.PENDING)
                .build());
        when(simplePaymentService.completePayment("PAYABC123DEF456", "FT001")).thenReturn(true);

        ResponseEntity<?> response = controller.receive(
            body, null, null, null, "test-api-key", null);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        verify(simplePaymentService).completePayment("PAYABC123DEF456", "FT001");
    }

    @Test
    void rejectsAmountMismatch() {
        String body = "{\"content\":\"PAYABC123DEF456\",\"amount\":199999,\"transactionId\":\"FT002\"}";
        when(simplePaymentService.getPaymentByReference("PAYABC123DEF456"))
            .thenReturn(SimplePayment.builder()
                .referenceCode("PAYABC123DEF456")
                .amount(new BigDecimal("200000"))
                .status(PaymentStatus.PENDING)
                .build());
        ResponseEntity<?> response = controller.receive(
            body, null, null, null, "test-api-key", null);

        assertEquals(HttpStatus.CONFLICT, response.getStatusCode());
    }

    @Test
    void acceptsHexHmacSignature() throws Exception {
        String body = "{\"content\":\"PAYABC123DEF456\",\"amount\":200000,\"transactionId\":\"FT003\"}";
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(
            "test-webhook-secret".getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        byte[] digest = mac.doFinal(body.getBytes(StandardCharsets.UTF_8));
        StringBuilder signature = new StringBuilder();
        for (byte value : digest) signature.append(String.format("%02x", value));
        when(simplePaymentService.getPaymentByReference("PAYABC123DEF456"))
            .thenReturn(SimplePayment.builder()
                .referenceCode("PAYABC123DEF456")
                .amount(new BigDecimal("200000"))
                .status(PaymentStatus.PENDING)
                .build());
        when(simplePaymentService.completePayment("PAYABC123DEF456", "FT003")).thenReturn(true);

        ResponseEntity<?> response = controller.receive(
            body, "sha256=" + signature, null, null, null, null);

        assertEquals(HttpStatus.OK, response.getStatusCode());
    }

    @Test
    void rejectsMissingAmountOrTransactionId() {
        ResponseEntity<?> missingAmount = controller.receive(
            "{\"content\":\"PAYABC123DEF456\",\"transactionId\":\"FT004\"}",
            null, null, null, "test-api-key", null);
        ResponseEntity<?> missingTransactionId = controller.receive(
            "{\"content\":\"PAYABC123DEF456\",\"amount\":200000}",
            null, null, null, "test-api-key", null);

        assertEquals(HttpStatus.BAD_REQUEST, missingAmount.getStatusCode());
        assertEquals(HttpStatus.BAD_REQUEST, missingTransactionId.getStatusCode());
    }

    @Test
    void rejectsBatchPayloadInsteadOfSilentlyDroppingRecords() {
        String body = """
            {"records":[
              {"content":"PAYABC123DEF456","amount":200000,"transactionId":"FT006"},
              {"content":"PAYXYZ123DEF456","amount":300000,"transactionId":"FT007"}
            ]}
            """;

        ResponseEntity<?> response = controller.receive(
            body, null, null, null, "test-api-key", null);

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        verifyNoInteractions(simplePaymentService);
    }

    @Test
    void trimsBankTransactionIdBeforeCompletingPayment() {
        String body = "{\"content\":\"PAYABC123DEF456\",\"amount\":200000,\"transactionId\":\" FT008 \"}";
        when(simplePaymentService.getPaymentByReference("PAYABC123DEF456"))
            .thenReturn(SimplePayment.builder()
                .referenceCode("PAYABC123DEF456")
                .amount(new BigDecimal("200000"))
                .status(PaymentStatus.PENDING)
                .build());
        when(simplePaymentService.completePayment("PAYABC123DEF456", "FT008")).thenReturn(true);

        ResponseEntity<?> response = controller.receive(
            body, null, null, null, "test-api-key", null);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        verify(simplePaymentService).completePayment("PAYABC123DEF456", "FT008");
    }

    @Test
    void rejectsUnconfiguredWebhookAuthenticationEvenForMockProvider() {
        bankApiConfig.setProvider("mock");
        bankApiConfig.setWebhookSecret(null);
        bankApiConfig.setApiKey(null);

        ResponseEntity<?> response = controller.receive(
            "{\"content\":\"PAYABC123DEF456\",\"amount\":200000,\"transactionId\":\"FT005\"}",
            null, null, null, null, null);

        assertEquals(HttpStatus.UNAUTHORIZED, response.getStatusCode());
    }
}
