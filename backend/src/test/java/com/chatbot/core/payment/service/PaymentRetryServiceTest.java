package com.chatbot.core.payment.service;

import com.chatbot.core.payment.common.audit.PaymentAuditLog.AuditAction;
import com.chatbot.core.payment.common.audit.PaymentAuditService;
import com.chatbot.core.payment.transaction.dto.DepositResponse;
import com.chatbot.core.payment.transaction.exception.PaymentNotFoundException;
import com.chatbot.core.payment.transaction.model.PaymentStatus;
import com.chatbot.core.payment.transaction.model.SimplePayment;
import com.chatbot.core.payment.transaction.repository.SimplePaymentRepository;
import com.chatbot.core.payment.transaction.service.PaymentRetryService;
import com.chatbot.core.payment.transaction.service.SimplePaymentService;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PaymentRetryServiceTest {

    @Test
    void retryAuditsNewReferenceWithoutDuplicatingCreatedMetric() {
        SimplePaymentRepository paymentRepository = mock(SimplePaymentRepository.class);
        PaymentAuditService auditService = mock(PaymentAuditService.class);
        SimplePaymentService simplePaymentService = mock(SimplePaymentService.class);
        PaymentRetryService retryService =
            new PaymentRetryService(paymentRepository, auditService, simplePaymentService);
        SimplePayment originalPayment = SimplePayment.builder()
            .referenceCode("OLD-REF")
            .userId(7L)
            .tenantId(9L)
            .amount(new BigDecimal("25000"))
            .currency("VND")
            .status(PaymentStatus.EXPIRED)
            .build();
        DepositResponse newPayment = new DepositResponse();
        newPayment.setReferenceCode("NEW-REF");
        when(paymentRepository.findByReferenceCodeAndTenantId("OLD-REF", 9L))
            .thenReturn(Optional.of(originalPayment));
        when(simplePaymentService.createDeposit(
                org.mockito.ArgumentMatchers.any(), eq(7L), eq(9L)))
            .thenReturn(newPayment);

        assertSame(newPayment, retryService.retryPayment("OLD-REF", 7L, 9L));

        verify(auditService).logPaymentAction(
            eq("NEW-REF"),
            eq(7L),
            eq(9L),
            eq(AuditAction.PAYMENT_RETRIED),
            isNull(),
            eq("PENDING"),
            eq(new BigDecimal("25000")),
            contains("OLD-REF"),
            isNull());
        verify(simplePaymentService).createDeposit(
            org.mockito.ArgumentMatchers.any(), eq(7L), eq(9L));
    }

    @Test
    void retryRequiresOriginalPaymentInTenant() {
        SimplePaymentRepository paymentRepository = mock(SimplePaymentRepository.class);
        PaymentRetryService retryService = new PaymentRetryService(
            paymentRepository,
            mock(PaymentAuditService.class),
            mock(SimplePaymentService.class));
        when(paymentRepository.findByReferenceCodeAndTenantId("OTHER-REF", 9L))
            .thenReturn(Optional.empty());

        org.junit.jupiter.api.Assertions.assertThrows(PaymentNotFoundException.class,
            () -> retryService.retryPayment("OTHER-REF", 7L, 9L));
    }
}
