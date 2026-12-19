package com.chatbot.core.payment.transaction.controller;

import com.chatbot.config.JacksonConfig;
import com.chatbot.core.payment.transaction.dto.PaymentReasonRequest;
import com.chatbot.core.payment.transaction.model.SimplePayment;
import com.chatbot.core.payment.transaction.service.PaymentCancellationService;
import com.chatbot.core.payment.transaction.service.PaymentContextService;
import com.chatbot.core.payment.transaction.service.PaymentRefundService;
import com.chatbot.core.payment.transaction.service.PaymentRetryService;
import com.chatbot.core.payment.transaction.service.PaymentSseService;
import com.chatbot.core.payment.transaction.service.SimplePaymentService;
import com.chatbot.core.tenant.service.TenantPermissionValidator;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.userdetails.UserDetails;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PaymentReasonRequestContractTest {

    private final ObjectMapper objectMapper = new JacksonConfig().objectMapper();

    @Test
    void cancellationAppliesDefaultOnlyWhenReasonFieldIsAbsent() throws Exception {
        SimplePaymentService simplePaymentService = mock(SimplePaymentService.class);
        PaymentContextService paymentContextService = mock(PaymentContextService.class);
        PaymentCancellationService cancellationService = mock(PaymentCancellationService.class);
        TenantPermissionValidator permissionValidator = mock(TenantPermissionValidator.class);
        SimplePayment payment = SimplePayment.builder().userId(7L).build();
        UserDetails user = mock(UserDetails.class);
        HttpServletRequest httpRequest = mock(HttpServletRequest.class);
        when(user.getUsername()).thenReturn("owner@example.test");
        when(paymentContextService.extractUserId(user)).thenReturn(7L);
        when(paymentContextService.extractTenantId(httpRequest)).thenReturn(3L);
        when(permissionValidator.isOwner(3L, "owner@example.test")).thenReturn(true);
        when(simplePaymentService.getPaymentByReference("REF-1")).thenReturn(payment);
        SimplePaymentController controller = createController(
                simplePaymentService, paymentContextService, cancellationService, mock(PaymentRefundService.class),
                permissionValidator);

        ResponseEntity<com.chatbot.shared.dto.ApiResponse<String>> missingReason =
                controller.cancelPayment("REF-1", readRequest("{}"), user, httpRequest);
        ResponseEntity<com.chatbot.shared.dto.ApiResponse<String>> nullReason =
                controller.cancelPayment("REF-1", readRequest("{\"reason\":null}"), user, httpRequest);

        assertEquals(HttpStatus.OK, missingReason.getStatusCode());
        assertEquals(HttpStatus.OK, nullReason.getStatusCode());
        verify(cancellationService).cancelPayment("REF-1", "User requested cancellation");
        verify(cancellationService).cancelPayment("REF-1", null);
    }

    @Test
    void refundAppliesDefaultOnlyWhenReasonFieldIsAbsent() throws Exception {
        PaymentContextService paymentContextService = mock(PaymentContextService.class);
        PaymentRefundService refundService = mock(PaymentRefundService.class);
        UserDetails user = mock(UserDetails.class);
        when(paymentContextService.extractUserId(user)).thenReturn(9L);
        SimplePaymentController controller = createController(
                mock(SimplePaymentService.class), paymentContextService, mock(PaymentCancellationService.class),
                refundService, mock(TenantPermissionValidator.class));

        ResponseEntity<com.chatbot.shared.dto.ApiResponse<String>> missingReason =
                controller.refundPayment("REF-2", readRequest("{}"), user);
        ResponseEntity<com.chatbot.shared.dto.ApiResponse<String>> nullReason =
                controller.refundPayment("REF-2", readRequest("{\"reason\":null}"), user);

        assertEquals(HttpStatus.OK, missingReason.getStatusCode());
        assertEquals(HttpStatus.OK, nullReason.getStatusCode());
        verify(refundService).refundPayment("REF-2", "Admin refund", 9L);
        verify(refundService).refundPayment("REF-2", null, 9L);
    }

    private PaymentReasonRequest readRequest(String json) throws Exception {
        return objectMapper.readValue(json, PaymentReasonRequest.class);
    }

    private SimplePaymentController createController(
            SimplePaymentService simplePaymentService,
            PaymentContextService paymentContextService,
            PaymentCancellationService cancellationService,
            PaymentRefundService refundService,
            TenantPermissionValidator permissionValidator) {
        return new SimplePaymentController(
                simplePaymentService,
                mock(PaymentSseService.class),
                paymentContextService,
                cancellationService,
                refundService,
                mock(PaymentRetryService.class),
                permissionValidator);
    }
}
