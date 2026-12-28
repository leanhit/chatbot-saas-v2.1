package com.chatbot.core.payment.controller;

import com.chatbot.core.payment.transaction.controller.SimplePaymentController;
import com.chatbot.core.payment.transaction.exception.PaymentNotFoundException;
import com.chatbot.core.payment.transaction.model.SimplePayment;
import com.chatbot.core.payment.transaction.service.PaymentCancellationService;
import com.chatbot.core.payment.transaction.service.PaymentContextService;
import com.chatbot.core.payment.transaction.service.PaymentRefundService;
import com.chatbot.core.payment.transaction.service.PaymentRetryService;
import com.chatbot.core.payment.transaction.service.PaymentSseService;
import com.chatbot.core.payment.transaction.service.SimplePaymentService;
import com.chatbot.core.kernel.tenant.exception.InsufficientPermissionException;
import com.chatbot.core.kernel.tenant.TenantPermissionValidator;
import com.chatbot.shared.dto.ApiResponse;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.Mockito.*;

class SimplePaymentControllerSseTest {

    private SimplePaymentService simplePaymentService;
    private PaymentContextService paymentContextService;
    private SimplePaymentController controller;
    private final UserDetails user = User.withUsername("owner@example.com")
        .password("password")
        .authorities("ROLE_USER")
        .build();
    private final HttpServletRequest request = mock(HttpServletRequest.class);

    @BeforeEach
    void setUp() {
        simplePaymentService = mock(SimplePaymentService.class);
        paymentContextService = mock(PaymentContextService.class);
        controller = new SimplePaymentController(
            simplePaymentService,
            mock(PaymentSseService.class),
            paymentContextService,
            mock(PaymentCancellationService.class),
            mock(PaymentRefundService.class),
            mock(PaymentRetryService.class),
            mock(TenantPermissionValidator.class)
        );
    }

    @Test
    void sseWithoutUserReturnsUnauthorizedApiResponse() {
        var response = controller.subscribePaymentEvents("REF-1", null, request);

        assertApiError(response, HttpStatus.UNAUTHORIZED);
    }

    @Test
    void sseWithInsufficientTenantAccessReturnsForbiddenApiResponse() {
        when(paymentContextService.extractUserId(user)).thenReturn(7L);
        when(paymentContextService.extractTenantId(request)).thenReturn(9L);
        doThrow(new InsufficientPermissionException("Tenant access denied"))
            .when(paymentContextService).validateTenantAccess(7L, 9L);

        var response = controller.subscribePaymentEvents("REF-1", user, request);

        assertApiError(response, HttpStatus.FORBIDDEN);
    }

    @Test
    void paymentStatusRejectsUserOutsideTenantBeforeReadingPayment() {
        when(paymentContextService.extractUserId(user)).thenReturn(7L);
        when(paymentContextService.extractTenantId(request)).thenReturn(9L);
        doThrow(new InsufficientPermissionException("Tenant access denied"))
            .when(paymentContextService).validateTenantAccess(7L, 9L);

        var response = controller.checkPaymentStatus("REF-1", user, request);

        assertApiErrorBody(response, HttpStatus.FORBIDDEN);
        verify(simplePaymentService, never()).getPaymentByReferenceAndTenant(anyString(), anyLong());
    }

    @Test
    void paymentStatusRejectsAnotherUsersPaymentInSameTenant() {
        when(paymentContextService.extractUserId(user)).thenReturn(7L);
        when(paymentContextService.extractTenantId(request)).thenReturn(9L);
        SimplePayment payment = SimplePayment.builder().userId(8L).tenantId(9L).build();
        when(simplePaymentService.getPaymentByReferenceAndTenant("REF-1", 9L)).thenReturn(payment);

        var response = controller.checkPaymentStatus("REF-1", user, request);

        assertApiErrorBody(response, HttpStatus.FORBIDDEN);
        verify(simplePaymentService, never()).checkPaymentStatus(anyString());
    }

    @Test
    void sseForUnknownPaymentReturnsNotFoundApiResponse() {
        when(paymentContextService.extractUserId(user)).thenReturn(7L);
        when(paymentContextService.extractTenantId(request)).thenReturn(9L);
        when(simplePaymentService.getPaymentByReferenceAndTenant("REF-1", 9L))
            .thenThrow(new PaymentNotFoundException("REF-1"));

        var response = controller.subscribePaymentEvents("REF-1", user, request);

        assertApiError(response, HttpStatus.NOT_FOUND);
    }

    @Test
    void debugContextDoesNotReturnInternalExceptionDetails() {
        when(paymentContextService.extractUserId(user)).thenThrow(new IllegalStateException("private detail"));

        var response = controller.debugContext(user, request);

        assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, response.getStatusCode());
        ApiResponse<?> body = response.getBody();
        assertFalse(body.isSuccess());
        assertEquals("Failed to inspect payment context", body.getMessage());
    }

    @Test
    void debugContextRejectsUsersOutsideRequestedTenant() {
        when(paymentContextService.extractUserId(user)).thenReturn(7L);
        when(paymentContextService.extractTenantId(request)).thenReturn(9L);
        doThrow(new InsufficientPermissionException("Tenant access denied"))
            .when(paymentContextService).validateTenantAccess(7L, 9L);

        var response = controller.debugContext(user, request);

        assertEquals(HttpStatus.FORBIDDEN, response.getStatusCode());
        ApiResponse<?> body = response.getBody();
        assertFalse(body.isSuccess());
        assertEquals("Tenant access denied", body.getMessage());
    }

    private void assertApiError(org.springframework.http.ResponseEntity<?> response, HttpStatus expectedStatus) {
        assertEquals(expectedStatus, response.getStatusCode());
        assertEquals(MediaType.APPLICATION_JSON, response.getHeaders().getContentType());
        assertApiErrorBody(response, expectedStatus);
    }

    private void assertApiErrorBody(org.springframework.http.ResponseEntity<?> response, HttpStatus expectedStatus) {
        assertEquals(expectedStatus, response.getStatusCode());
        ApiResponse<?> body = (ApiResponse<?>) response.getBody();
        assertFalse(body.isSuccess());
    }
}
